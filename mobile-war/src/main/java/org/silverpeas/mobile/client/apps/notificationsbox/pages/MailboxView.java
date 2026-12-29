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

package org.silverpeas.mobile.client.apps.notificationsbox.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.notificationsbox.resources.NotificationsMessages;
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.client.components.base.*;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.client.resources.ApplicationResources;
import org.silverpeas.mobile.shared.dto.notifications.MailboxPage.Message;

abstract class MailboxView extends PageContent {
  static final ApplicationMessages app = GWT.create(ApplicationMessages.class);
  static final NotificationsMessages msg = GWT.create(NotificationsMessages.class);
  private static final ApplicationResources icons = GWT.create(ApplicationResources.class);
  final FlowPanel body = panel("content ui-content ui-body-a nb");

  MailboxView() {
    initWidget(body);
  }

  static FlowPanel panel(String style) {
    FlowPanel p = new FlowPanel();
    p.setStyleName(style);
    return p;
  }

  static Label label(String text, String style) {
    Label l = new Label(text);
    l.setStyleName(style);
    return l;
  }

  static Button button(String text, String style, Runnable action) {
    Button b = new Button();
    b.setText(text);
    b.setStyleName(style);
    b.addClickHandler(e -> action.run());
    return b;
  }

  static class Menu extends ActionItem {
    Menu(String id, String text, Runnable action) {
      setId("mailbox-" + id);
      Anchor a = new Anchor();
      a.setText(text);
      a.setHref("#");
      if ("delete".equals(id)) asDestructive();
      a.addClickHandler(e -> {
        e.preventDefault();
        ActionsMenu.close(getElement());
        action.run();
      });
      HTMLPanel item = new HTMLPanel("li", "");
      item.add(a);
      initWidget(item);
    }
  }

  static String title(Message m) {
    return m.title.isEmpty() ? msg.noSubject() : m.title;
  }

  static String author(Message m) {
    return m.isSended() ? msg.sentByMe() : m.author.isEmpty() ? msg.sender() : m.author;
  }

  static Widget portrait(Message m) {
    FlowPanel box = panel("nb-avatar");
    String[] words = author(m).split("[ @.]+");
    String initials = "";
    if (words.length > 0 && !words[0].isEmpty()) initials = words[0].substring(0, 1);
    if (words.length > 1 && !words[words.length - 1].isEmpty()) initials += words[words.length - 1].substring(0, 1);
    box.add(label(initials.toUpperCase(), ""));
    box.getElement().setAttribute("aria-hidden", "true");
    // Silvermail stores a display name, not a reliable sender id.
    addOwnAvatar(box, m);
    return box;
  }

  private static void addOwnAvatar(FlowPanel box, Message m) {
    String avatar = SpMobil.getUser().getAvatar();
    if ((m.isSended() || (!m.author.isEmpty() && m.author.equalsIgnoreCase(SpMobil.getUser().geteMail())))
        && avatar != null && !avatar.isEmpty() && !avatar.endsWith("/directory/jsp/icons/avatar.png")) {
      Image image = new Image();
      image.setAltText("");
      image.addErrorHandler(e -> image.setVisible(false));
      image.setUrl(avatar);
      box.add(image);
    }
  }

  static String day(Message m) {
    String date = date(m.time, msg.locale(), false);
    if (date.equals(date(System.currentTimeMillis(), msg.locale(), false))) return msg.today();
    if (date.equals(date(yesterday(), msg.locale(), false))) return msg.yesterday();
    return date;
  }

  private static native double yesterday() /*-{
    var d = new $wnd.Date();
    return d.setDate(d.getDate()-1);
  }-*/;

  static native String date(double time, String locale, boolean clock) /*-{
    var d = new $wnd.Date(time);
    return clock ? d.toLocaleTimeString(locale, {hour:'2-digit', minute:'2-digit'}) :
      d.toLocaleDateString(locale,{day:'numeric', month:'long',year:'numeric'});
  }-*/;

  static String link(Message m) {
    return resolve(m.link, ApplicationContext.path());
  }

  private static native String resolve(String raw, String context) /*-{
    if (!raw) return "";
    try {
      var u = new $wnd.URL(raw, $wnd.location.origin + context + "/");
      if (!/^https?:$/.test(u.protocol) || u.username || u.password) return "";
      if (u.pathname.indexOf("/silverpeas/") === 0 &&
          (u.hostname === $wnd.location.hostname || u.hostname === "localhost" || u.hostname === "127.0.0.1"))
        return $wnd.location.origin + context + u.pathname.substring("/silverpeas".length) + u.search + u.hash;
      if (/^\/R[A-Za-z]/.test(raw)) return $wnd.location.origin + context + raw;
      return u.href;
    } catch (ignore) { return ""; }
  }-*/;

  static void source(FlowPanel box, Message m) {
    if (m.source.isEmpty()) return;
    FlowPanel line = panel("nb-source");
    // Only the bundled icon is HTML. Notification fields are always plain text.
    String url = m.link.toLowerCase();
    String svg = icons.directoryMail().getText();
    if (url.contains("resourcesmanager")) svg = icons.bookonline().getText();
    else if (url.contains("almanach") || url.contains("/event/") || calendarLink(m.link)) svg = icons.calendar().getText();
    else if (url.contains("/publication/") || url.contains("kmelia") || url.contains("/file/")) svg = icons.ged().getText();
    else if (url.contains("quickinfo")) svg = icons.news().getText();
    else if (url.contains("gallery")) svg = icons.mediaLib().getText();
    else if (url.contains("blog")) svg = icons.blog().getText();
    line.add(new HTML(svg));
    line.add(label(m.source, "nb-source-name"));
    box.add(line);
  }

  private static native boolean calendarLink(String url) /*-{
    var match = url.match(/\/Contribution\/([a-zA-Z0-9_+-]+)/);
    try { return !!match && /:CalendarEvent:/.test($wnd.atob(match[1].replace(/-/g,"+").replace(/_/g,"/"))); }
    catch (ignore) { return false; }
  }-*/;
}
