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

import com.google.gwt.core.client.GWT;
import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.apps.resourcesManager.resources.ResourcesManagerMessages;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.reservations.*;

import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Set;

public abstract class BookingPage extends PageContent {
  static final ResourcesManagerMessages msg = GWT.create(ResourcesManagerMessages.class);
  private static final BookingDefaults defaults = GWT.create(BookingDefaults.class);
  static final DateTimeFormat ISO = DateTimeFormat.getFormat("yyyy-MM-dd");
  static final DateTimeFormat CLOCK = DateTimeFormat.getFormat("HH:mm");
  static final DateTimeFormat TIME = DateTimeFormat.getFormat(msg.timePattern());
  static final long MINUTE = 60000L;
  final FlowPanel body = panel("content ui-content ui-body-a booking");

  BookingPage() { initWidget(body); }

  static String day(Date date) {
    return formatDay(date.getTime(), msg.dateLocale(), false);
  }

  static native String formatDay(double timestamp, String locale, boolean abbreviated) /*-{
    var options = abbreviated ? {day:"numeric", month:"long"} :
        {weekday:"long", day:"numeric", month:"long", year:"numeric"};
    return new $wnd.Date(timestamp).toLocaleDateString(locale, options);
  }-*/;

  static int positive(String value, int fallback) {
    try {
      int n = Integer.parseInt(value.trim());
      return n > 0 ? n : fallback;
    } catch (RuntimeException e) { return fallback; }
  }

  public static int windowDays() {
    return positive(ResourcesManager.getParam("reservations.window.days"), defaults.windowDays());
  }

  static int step() {
    return positive(ResourcesManager.getParam("reservations.step.minutes"), defaults.step());
  }

  static int defaultDuration() {
    return positive(ResourcesManager.getParam("reservations.duration.minutes"), defaults.duration());
  }

  static Set<Integer> durations() {
    String value = ResourcesManager.getParam("reservations.durations.minutes");
    Set<Integer> result = new LinkedHashSet<>();
    for (String config : new String[]{value, defaults.durations()}) {
      if (config == null) continue;
      for (String item : config.split(",")) {
        int n = positive(item, 0);
        if (n > 0) result.add(n);
      }
      if (!result.isEmpty()) break;
    }
    return result;
  }

  static FocusPanel clickable(Widget content, Runnable action) {
    FocusPanel target = new FocusPanel(content);
    target.setStyleName("bk-target");
    target.getElement().setAttribute("role", "button");
    activate(target, action);
    return target;
  }

  static void activate(FocusPanel target, Runnable action) {
    target.addClickHandler(e -> action.run());
    target.addKeyDownHandler(e -> {
      if (e.getNativeKeyCode() == 13 || e.getNativeKeyCode() == 32) {
        e.preventDefault();
        action.run();
      }
    });
  }

  static FlowPanel panel(String style) {
    FlowPanel p = new FlowPanel();
    p.setStyleName(style);
    return p;
  }

  static Label label(String text, String style) {
    Label l = new Label(text == null ? "" : text);
    l.setStyleName(style);
    return l;
  }

  static Button button(String text, String style, Runnable action) {
    Button b = new Button();
    b.setText(text);
    b.setStyleName(style);
    b.getElement().setAttribute("type", "button");
    b.addClickHandler(e -> action.run());
    return b;
  }

  static Button icon(String text, String style, Runnable action) {
    Button b = button("", "bk-icon " + style, action);
    b.setTitle(text);
    b.getElement().setAttribute("aria-label", text);
    return b;
  }

  static TextBox search(String text, Runnable change) {
    TextBox input = new TextBox();
    input.setStyleName("bk-search");
    input.getElement().setAttribute("placeholder", text);
    input.getElement().setAttribute("aria-label", text);
    input.getElement().setAttribute("type", "search");
    input.getElement().setPropertyObject("oninput", handler(change));
    return input;
  }

  private static native com.google.gwt.core.client.JavaScriptObject handler(Runnable change) /*-{
    return $entry(function(){change.@java.lang.Runnable::run()();});
  }-*/;

  static Date start(ReservationDTO r) { return new Date(Long.parseLong(r.getStartDate())); }
  static Date end(ReservationDTO r) { return new Date(Long.parseLong(r.getEndDate())); }
  static String duration(long minutes) {
    return minutes % 60 == 0 ? msg.hours(String.valueOf(minutes / 60)) :
        msg.minutes(String.valueOf(minutes));
  }
  static String range(ReservationDTO r) {
    Date a = start(r), b = end(r);
    return TIME.format(a) + " – " + (ISO.format(a).equals(ISO.format(b)) ? "" : day(b) + " ") +
        TIME.format(b) + " · " + duration((b.getTime() - a.getTime()) / MINUTE);
  }

  static String status(String code) {
    return "V".equals(code) ? msg.confirmed() : "R".equals(code) ? msg.refused() : msg.waiting();
  }

  static Label statusLabel(ReservationDTO r) {
    int confirmed = 0;
    for (ResourceDTO res : r.getResources()) if ("V".equals(res.getReservationStatus())) confirmed++;
    int size = r.getResources().size();
    String text = status(r.getStatus());
    boolean partial = confirmed > 0 && confirmed < size;
    if (partial) {
      text = msg.partial(String.valueOf(confirmed), String.valueOf(size)) + " · " + text;
    }
    return label(text, "bk-state bk-" + r.getStatus() +
        (partial && "A".equals(r.getStatus()) ? " bk-partial" : ""));
  }
}
