/*
 * Copyright (C) 2000 - 2026 Silverpeas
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
 * Silverpeas's FLOSS exception, and it is also available here:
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

package org.silverpeas.mobile.client.apps.discussion.pages;

import org.silverpeas.mobile.client.common.resources.DiscussionConfig;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import com.google.gwt.user.client.ui.ListBox;
import com.google.gwt.user.client.ui.TextArea;
import com.google.gwt.user.client.ui.TextBox;
import com.google.gwt.user.client.ui.Widget;
import elemental2.dom.HTMLInputElement;
import jsinterop.base.Js;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.CalendarChoice;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Channel;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.EventOptions;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.EventRequest;

final class CreateEventPage extends DiscussionPage {
  private final Channel channel;
  private final String threadId;
  private final Runnable created;
  private final FlowPanel form = new FlowPanel();
  private final ListBox calendar = new ListBox();
  private final TextBox subject = new TextBox();
  private final TextBox start = new TextBox();
  private final TextBox end = new TextBox();
  private final HTMLInputElement from = dateTime(start);
  private final HTMLInputElement to = dateTime(end);
  private final Label zone = new Label();
  private final TextArea description = new TextArea();
  private final Label invitees = new Label();
  private final Button create = button(msg.create(), this::submit);
  private boolean endEdited;
  private double duration;

  CreateEventPage(App app, String instance, Channel channel, String threadId, Runnable created) {
    super(app, instance);
    this.channel = channel;
    this.threadId = threadId;
    this.created = created;
    title(msg.newEvent());
    form.setStyleName("discussion-preferences discussion-event-form");
    form.add(new Label((threadId == null ? "# " : msg.thread() + " · # ") + name(channel)));
    field(msg.calendar(), calendar);
    subject.setMaxLength(DiscussionConfig.TITLE);
    field(msg.eventTitle(), subject);
    field(msg.eventStart(), start);
    field(msg.eventEnd(), end);
    // Keep the proposed duration in wall-clock time, independent of the phone's time zone.
    from.addEventListener("input", e -> {
      if (!endEdited && !from.value.isEmpty()) to.valueAsNumber = from.valueAsNumber + duration;
    });
    to.addEventListener("input", e -> endEdited = true);
    form.add(zone);
    description.setVisibleLines(3);
    description.getElement().setAttribute("maxlength", String.valueOf(DiscussionConfig.DESCRIPTION));
    field(msg.eventDescription(), description);
    form.add(invitees);
    form.add(create);
    form.setVisible(false);
    content.add(form);
  }

  private void field(String label, Widget input) {
    FlowPanel row = new FlowPanel("label");
    row.add(new Label(label));
    row.add(input);
    form.add(row);
  }

  private static HTMLInputElement dateTime(TextBox box) {
    HTMLInputElement field = Js.uncheckedCast(box.getElement());
    field.type = "datetime-local";
    field.required = true;
    field.min = "0001-01-01T00:00";
    field.max = "9999-12-31T23:59";
    return field;
  }

  @Override void clearData() {
    calendar.clear();
    form.setVisible(false);
  }

  @Override void reload() {
    super.reload();
    clearData();
    this.<EventOptions>call(cb -> service.eventOptions(instance, channel.id, cb), options -> {
      if (options.calendars.length == 0) {
        status.setText(msg.noCalendar());
        return;
      }
      for (CalendarChoice choice : options.calendars) calendar.addItem(choice.label, choice.id);
      start.setText(options.defaults.start);
      end.setText(options.defaults.end);
      duration = to.valueAsNumber - from.valueAsNumber;
      endEdited = false;
      zone.setText(msg.eventZone() + " · " + options.defaults.zone);
      invitees.setText(msg.invitees(Integer.toString(options.inviteCount)));
      status.setText("");
      form.setVisible(true);
    }, () -> {});
  }

  @Override String invalidInput() {
    return msg.invalidEvent();
  }

  private void submit() {
    if (!create.isEnabled() || calendar.getSelectedIndex() < 0) return;
    if (subject.getText().trim().isEmpty()) {
      status.setText(msg.invalidEvent());
      subject.setFocus(true);
      return;
    }
    if (!from.reportValidity() || !to.reportValidity()) return;
    if (to.valueAsNumber <= from.valueAsNumber) {
      status.setText(msg.invalidPeriod());
      end.setFocus(true);
      return;
    }
    EventRequest event = new EventRequest();
    event.calendarId = calendar.getSelectedValue();
    event.title = subject.getText().trim();
    event.description = description.getText();
    event.start = start.getText();
    event.end = end.getText();
    if (threadId != null) event.threadRootId = threadId;
    create.setEnabled(false);
    status.setText(msg.loading());
    this.<Void>call(cb -> service.createEvent(instance, channel.id, event, cb), ignored -> {
      created.run();
      back();
    }, () -> create.setEnabled(true));
  }
}
