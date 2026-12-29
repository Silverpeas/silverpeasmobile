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

import com.google.gwt.dom.client.Element;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import org.silverpeas.mobile.client.apps.sharesbox.TicketLink;
import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;

final class ShareQrPage extends ShareView {
  ShareQrPage(TicketDTO ticket) {
    setPageTitle(msg.qr());
    body.addStyleName("sb-qr");
    body.add(label(name(ticket), "nb-title"));
    FlowPanel image = panel("sb-code");
    body.add(image);
    body.add(label(ticket.getEndDate() == null ? msg.forever() : msg.until(end(ticket)), "sb-until"));
    if (ticket.isCodeProtected()) body.add(label(msg.byCode(), "sb-lock"));
    Button send = new Button(msg.sendQr());
    send.setStyleName("nb-primary");
    send.setVisible(false);
    body.add(send);
    Label status = label("", "nb-empty");
    status.getElement().setAttribute("role", "status");
    body.add(status);
    prepare(image.getElement(), TicketLink.url(ticket), msg.qr(), send.getElement(),
        status.getElement(), msg.noQr(), msg.qrFailed());
    send.addClickHandler(e -> {
      if (TicketLink.isActive(ticket)) share(send.getElement());
      else back();
    });
  }

  // Prepare the PNG before the tap so Web Share retains the user gesture.
  private static native void prepare(Element image, String url, String title, Element send,
      Element status, String error, String unsupported) /*-{
    try {
      $wnd.drawAppQR(image, url, title);
      var canvas = image.querySelector('canvas');
      if (!canvas) throw new Error();
      var nav = $wnd.navigator;
      if (!nav.share || !nav.canShare || !$wnd.File || !canvas.toBlob) {
        status.textContent = unsupported;
        return;
      }
      canvas.toBlob(function(blob) {
        try {
          if (!blob) throw new Error();
          var payload = {files:[new $wnd.File([blob], 'qr-code.png', {type:'image/png'})]};
          if (!nav.canShare(payload)) throw new Error();
          send.shareImage = function() {
            status.textContent = '';
            try {
              nav.share(payload)['catch'](function(e) {
                if (e.name !== 'AbortError') status.textContent = unsupported;
              });
            } catch (e) { status.textContent = unsupported; }
          };
          send.style.display = '';
        } catch (e) { status.textContent = unsupported; }
      }, 'image/png');
    } catch (e) { status.textContent = error; }
  }-*/;

  private static native void share(Element send) /*-{
    if (send.shareImage) send.shareImage();
  }-*/;
}
