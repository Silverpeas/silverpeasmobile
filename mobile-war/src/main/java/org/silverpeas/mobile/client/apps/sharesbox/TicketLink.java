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

package org.silverpeas.mobile.client.apps.sharesbox;

import com.google.gwt.core.client.GWT;
import com.google.gwt.dom.client.Element;
import com.google.gwt.http.client.URL;
import org.silverpeas.mobile.client.apps.sharesbox.resources.ShareMessages;
import org.silverpeas.mobile.client.common.network.NetworkHelper;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;

public final class TicketLink {
  private static final ShareMessages msg = GWT.create(ShareMessages.class);

  private TicketLink() {}

  public static String url(TicketDTO ticket) {
    return NetworkHelper.getHostname() + "/silverpeas/Ticket?Key=" +
        URL.encodeQueryString(ticket.getToken());
  }

  public static boolean isActive(TicketDTO ticket) {
    if (ticket.getToken() == null || ticket.getToken().isEmpty()) {
      return false;
    }
    try {
      int max = ticket.getNbAccessMax() == null ? 0 : Integer.parseInt(ticket.getNbAccessMax());
      if (max > 0 && Integer.parseInt(ticket.getNbAccess()) >= max) {
        return false;
      }
      // TicketEntity reverses the expiry comparison for temporary tickets.
      return ticket.getEndDate() == null ? !"false".equalsIgnoreCase(ticket.getValid()) :
          Long.parseLong(ticket.getEndDate()) > System.currentTimeMillis();
    } catch (NumberFormatException e) {
      return false;
    }
  }

  public static void show(Element container, TicketDTO ticket) {
    if (ticket.getToken() != null && !ticket.getToken().isEmpty()) {
      render(container, url(ticket), msg.link(),
          msg.copy(), msg.nativeShare(), msg.manualCopy(), msg.shareFailed(), false);
    }
  }

  public static void showApplicationLink(Element container, String url, String copy, String share,
      String copyFailed) {
    render(container, url, msg.link(), copy, share, copyFailed, msg.shareFailed(), true);
  }

  public static void showCode(Element container, String code) {
    if (code != null) {
      renderCode(container, code, msg.code(), msg.copyCode(), msg.shareCode(), msg.manualCopy(),
          msg.codeShareFailed(), msg.sendSeparately());
    }
  }

  private static native void renderCode(Element container, String code, String title, String copy,
      String share, String manual, String failed, String hint) /*-{
    $wnd.showTicketLink(container, code, {title:title, copy:copy, share:share,
      manual:manual, failed:failed, hint:hint}, $entry(function () {
        @org.silverpeas.mobile.client.apps.sharesbox.SecurityCodeField::copied()();
      }), true);
  }-*/;

  private static void copied() {
    Snackbar.show(msg.copied(), Snackbar.DELAY, Snackbar.INFO);
  }

  private static native void render(Element container, String url, String title, String copy,
      String share, String manual, String failed, boolean actionsOnly) /*-{
    $wnd.showTicketLink(container, url, {title:title, copy:copy, share:share,
      manual:manual, failed:failed, actionsOnly:actionsOnly}, $entry(function () {
        @org.silverpeas.mobile.client.apps.sharesbox.TicketLink::copied()();
      }));
  }-*/;
}
