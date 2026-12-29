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

package org.silverpeas.mobile.client.apps.resourcesManager.pages;

import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.shared.dto.reservations.*;
import java.util.*;
import com.google.gwt.i18n.client.DateTimeFormat;
import org.silverpeas.mobile.client.apps.resourcesManager.events.app.AddReservationEvent;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.components.Snackbar;

public class ReservationPage extends BookingPage {
  private static final DateTimeFormat LOCAL = DateTimeFormat.getFormat("yyyy-MM-dd'T'HH:mm");
  private final TextBox title = new TextBox();
  private final TextArea reason = new TextArea();
  private final TextBox date = input("date", msg.chooseDate());
  private final TextBox finish = input("date", msg.endDate());
  private final TextBox from = input("time", msg.startDate());
  private final TextBox to = input("time", msg.endDate());
  private final Map<Integer, Button> choices = new LinkedHashMap<>();
  private final ReservationDTO draft = new ReservationDTO();
  private final Button submit = button(msg.find(), "bk-primary", this::submit);
  private final boolean fromDetail;
  private long length;

  public ReservationPage() { this(null, false); }

  ReservationPage(ReservationDTO source, boolean editing) {
    fromDetail = source != null;
    setPageTitle(editing ? msg.editTitle() : msg.newReservation());
    body.addStyleName("guard-unsaved");
    body.add(label(msg.information(), "bk-section"));
    FlowPanel info = panel("bk-block");
    title.setMaxLength(ReservationDTO.TITLE_LIMIT);
    reason.getElement().setAttribute("maxlength", String.valueOf(ReservationDTO.REASON_LIMIT));
    field(info, msg.event() + " *", title);
    body.add(info);
    body.add(label(msg.slot(), "bk-section"));
    FlowPanel slot = panel("bk-block");
    FlowPanel quick = panel("bk-choice");
    quick.add(button(msg.today(), "", () -> choose(0)));
    quick.add(button(msg.tomorrow(), "", () -> choose(1)));
    slot.add(quick);
    FlowPanel times = panel("bk-timeslot");
    FlowPanel left = panel("bk-grow"), right = panel("bk-grow");
    field(left, msg.startDate() + " *", date);
    left.add(from);
    field(right, msg.endDate() + " *", finish);
    right.add(to);
    times.add(left);
    times.add(right);
    slot.add(times);
    slot.add(label(msg.duration(), "bk-field"));
    FlowPanel durations = panel("bk-choice");
    for (int n : durations()) {
      Button choice = button(duration(n), "", () -> {
        length = n * MINUTE;
        adjust();
      });
      choices.put(n, choice);
      durations.add(choice);
    }
    slot.add(durations);
    field(slot, msg.reason(), reason);
    body.add(slot);
    body.add(submit);
    long interval = step() * MINUTE;
    Date a = new Date((System.currentTimeMillis() / interval + 1) * interval);
    length = defaultDuration() * MINUTE;
    if (source != null) {
      title.setText(source.getEvenement());
      reason.setText(source.getReason() == null ? "" : source.getReason());
      draft.setResources(source.getResources());
      length = end(source).getTime() - start(source).getTime();
      if (editing) {
        draft.setId(source.getId());
        a = start(source);
      }
    }
    date.setText(ISO.format(a));
    from.setText(CLOCK.format(a));
    adjust();
    date.addChangeHandler(e -> adjust());
    from.addChangeHandler(e -> adjust());
    finish.addChangeHandler(e -> refreshDuration());
    to.addChangeHandler(e -> refreshDuration());
  }

  private static TextBox input(String type, String label) {
    TextBox input = new TextBox();
    input.getElement().setAttribute("type", type);
    input.getElement().setAttribute("aria-label", label);
    if ("date".equals(type)) input.getElement().setAttribute("min", ISO.format(new Date()));
    return input;
  }

  private void field(FlowPanel parent, String text, Widget widget) {
    parent.add(label(text, "bk-field"));
    widget.getElement().setAttribute("aria-label", text);
    parent.add(widget);
  }

  private void choose(int offset) {
    Date d = new Date();
    d.setDate(d.getDate() + offset);
    date.setText(ISO.format(d));
    adjust();
  }

  private Date read(TextBox day, TextBox hour) {
    String value = day.getText() + "T" + hour.getText();
    try {
      Date d = LOCAL.parseStrict(value);
      return value.equals(LOCAL.format(d)) ? d : null;
    } catch (IllegalArgumentException ex) { return null; }
  }

  private void adjust() {
    Date a = read(date, from);
    if (a == null) return;
    Date b = new Date(a.getTime() + length);
    finish.setText(ISO.format(b));
    to.setText(CLOCK.format(b));
    refreshDuration();
  }

  private void refreshDuration() {
    Date a = read(date, from), b = read(finish, to);
    boolean valid = a != null && b != null && b.after(a);
    if (valid) length = b.getTime() - a.getTime();
    for (Map.Entry<Integer, Button> entry : choices.entrySet()) {
      boolean active = valid && length == entry.getKey() * MINUTE;
      entry.getValue().setStyleName("bk-active", active);
      entry.getValue().getElement().setAttribute("aria-pressed", String.valueOf(active));
    }
    to.setStyleName("bk-invalid", !valid);
  }

  public boolean fromDetail() { return fromDetail; }
  public void ready() { submit.setEnabled(true); }

  private void submit() {
    Date a = read(date, from), b = read(finish, to);
    String error = null;
    if (title.getText().trim().isEmpty() || a == null || b == null) error = msg.required();
    else if (!b.after(a)) error = msg.errorDateOrder();
    else if (a.before(new Date())) error = msg.errorEarlierDate();
    if (error != null) {
      Snackbar.showWithCloseButton(error, Snackbar.WARNING);
      return;
    }
    draft.setEvenement(title.getText().trim());
    draft.setStartDate(String.valueOf(a.getTime()));
    draft.setEndDate(String.valueOf(b.getTime()));
    draft.setReason(reason.getText());
    AddReservationEvent event = new AddReservationEvent();
    event.setData(draft);
    submit.setEnabled(false);
    EventBus.getInstance().fireEvent(event);
  }
}
