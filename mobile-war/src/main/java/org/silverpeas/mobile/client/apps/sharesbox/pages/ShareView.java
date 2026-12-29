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

package org.silverpeas.mobile.client.apps.sharesbox.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.apps.sharesbox.TicketLink;
import org.silverpeas.mobile.client.apps.sharesbox.resources.ShareMessages;
import org.silverpeas.mobile.client.components.attachments.FileIcons;
import org.silverpeas.mobile.client.components.base.*;
import org.silverpeas.mobile.client.resources.ApplicationResources;
import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;
import java.util.Date;

abstract class ShareView extends PageContent {
  static final ShareMessages msg = GWT.create(ShareMessages.class);
  private static final ApplicationResources icons = GWT.create(ApplicationResources.class);
  final FlowPanel body = panel("content ui-body-a nb sb");

  ShareView() {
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

  static String name(TicketDTO t) {
    return t.getName() == null ? msg.detail() : t.getName();
  }

  static String date(String time) {
    return DateTimeFormat.getFormat(msg.datePattern()).format(new Date(Long.parseLong(time)));
  }

  static String end(TicketDTO t) {
    if (t.getEndDate() == null) return msg.forever();
    if (t.getEndDateStr() == null) return date(t.getEndDate());
    return DateTimeFormat.getFormat(msg.datePattern()).format(
        DateTimeFormat.getFormat("yyyy-MM-dd").parse(t.getEndDateStr()));
  }

  static boolean expired(TicketDTO t) {
    return t.getEndDate() != null && Long.parseLong(t.getEndDate()) <= System.currentTimeMillis();
  }

  static boolean limited(TicketDTO t) {
    return t.getNbAccessMax() != null && Integer.parseInt(t.getNbAccessMax()) > 0;
  }

  static String count(TicketDTO t) {
    return t.getNbAccess() + (limited(t) ? " / " + t.getNbAccessMax() : "");
  }

  static String status(TicketDTO t, boolean compact) {
    if (expired(t)) return compact ? msg.ended(end(t)) : msg.expired();
    if (limited(t) && Integer.parseInt(t.getNbAccess()) >= Integer.parseInt(t.getNbAccessMax()))
      return msg.exhausted();
    if (!TicketLink.isActive(t)) return msg.unavailable();
    if (!compact) return msg.active();
    return t.getEndDate() == null ? msg.forever() : msg.ends(end(t));
  }

  static FlowPanel summary(TicketDTO t, boolean compact) {
    FlowPanel row = panel("sb-summary");
    Widget icon;
    if (TicketDTO.supportsDownloadLimit(t.getSharedObjectType())) {
      Image image = new Image(GWT.getHostPageBaseURL() + "icons/files/file-type-" +
          FileIcons.fileIcon(name(t)) + ".svg");
      image.setAltText("");
      icon = image;
    } else {
      icon = new HTML(("Node".equalsIgnoreCase(t.getSharedObjectType()) ?
          icons.folder() : icons.publication()).getText());
    }
    icon.setStyleName("sb-icon");
    row.add(icon);
    FlowPanel text = panel("nb-text");
    text.add(label(name(t), "nb-subject nb-author"));
    Label state = label(status(t, compact), "sb-status");
    if (compact && t.isCodeProtected()) {
      state.addStyleName("sb-lock");
      state.getElement().setAttribute("aria-label", msg.byCode() + ", " + state.getText());
    }
    if (!compact && TicketLink.isActive(t)) state.addStyleName("sb-active");
    text.add(state);
    if (compact && TicketDTO.supportsDownloadLimit(t.getSharedObjectType()))
      text.add(label(msg.downloads() + " · " + count(t), "sb-status"));
    row.add(text);
    return row;
  }

  static class MenuAction extends ActionItem {
    MenuAction(String id, String label, Command command) {
      setId(id);
      HTMLPanel item = new HTMLPanel("li", "");
      Anchor anchor = new Anchor(label);
      anchor.setStyleName("");
      anchor.addClickHandler(event -> {
        ActionsMenu.close(getElement());
        command.execute();
      });
      item.add(anchor);
      initWidget(item);
    }
  }

}
