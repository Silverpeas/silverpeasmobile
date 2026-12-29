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

import com.google.gwt.user.client.ui.*;
import com.google.gwt.i18n.client.DateTimeFormat;
import org.silverpeas.mobile.client.apps.sharesbox.TicketLink;
import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;

import com.google.gwt.user.client.Command;
import org.silverpeas.mobile.client.apps.sharesbox.events.pages.SharesDeletedEvent;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.client.components.Snackbar;

import java.util.Collections;
import java.util.List;

public class SharePage extends ShareView {
  private TicketDTO data;

  public static SharePage created(TicketDTO ticket, String code) {
    SharePage page = new SharePage();
    // The creation response echoes the date entered in SharingPage, without an epoch.
    if ("1".equals(ticket.getValidity()) && ticket.getEndDate() == null &&
        ticket.getEndDateStr() != null && !ticket.getEndDateStr().isEmpty()) {
      java.util.Date end = DateTimeFormat.getFormat("dd/MM/yyyy HH:mm:ss")
          .parse(ticket.getEndDateStr() + " 23:59:59");
      ticket.setEndDateStr(DateTimeFormat.getFormat("yyyy-MM-dd").format(end));
      ticket.setEndDate(String.valueOf(end.getTime()));
    }
    page.data = ticket;
    ticket.setCodeProtected(code != null && !code.isEmpty());
    page.setPageTitle(msg.created());
    page.renderDetail(code);
    // Core returns a ticket without the content name. Enrich it as in the list.
    new RestMethodCallbackOnlineOnly<List<TicketDTO>>() {
      @Override public void attempt() {
        super.attempt();
        ServicesLocator.getServiceDocuments().getTickets(null, Collections.singletonList(ticket), this);
      }

      @Override public void onSuccess(RestMethod method, List<TicketDTO> result) {
        super.onSuccess(method, result);
        if (!result.isEmpty()) {
          ticket.setName(result.get(0).getName());

          page.body.remove(0);
          page.body.insert(summary(ticket, false), 0);
        }
      }
    }.attempt();
    return page;
  }

  public void setData(TicketDTO ticket, Command refreshList) {
    data = ticket;
    setPageTitle(msg.detail());
    addActionMenu(new MenuAction("edit-ticket", msg.edit(), () ->
        new EditSharePage(data, code -> {
          refreshList.execute();
          renderDetail(code);
        }).show()));
    addActionMenu(new MenuAction("delete-ticket", msg.delete(), () ->
        Snackbar.showConfirmation(msg.confirmOne(), this::delete, null, false)).asDestructive());
    renderDetail(null);
  }

  private void delete() {
    new RestMethodCallbackOnlineOnly<List<TicketDTO>>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceDocuments().deleteTickets(data.getComponentId(),
            Collections.singletonList(data), this);
      }

      @Override
      public void onSuccess(RestMethod method, List<TicketDTO> deleted) {
        super.onSuccess(method, deleted);
        EventBus.getInstance().fireEvent(new SharesDeletedEvent(deleted));
        if (SharePage.this.isVisible()) back();
      }
    }.attempt();
  }

  private void row(String title, String value) {
    FlowPanel row = panel("sb-field");
    row.add(label(title, "sb-key"));
    row.add(label(value, "sb-value"));
    body.add(row);
  }

  private void renderDetail(String code) {
    body.clear();
    body.add(summary(data, false));
    if (code != null && !code.isEmpty()) {
      body.add(label(msg.warning(), "sb-warning"));
      FlowPanel secret = panel("sb-secret");
      body.add(secret);
      TicketLink.showCode(secret.getElement(), code);
    }
    if (TicketLink.isActive(data)) {
      body.add(label(msg.distribution(), "nb-section"));
      FlowPanel actions = panel("sb-actions");
      body.add(actions);
      TicketLink.show(actions.getElement(), data);
      Button qr = new Button(msg.showQr());
      qr.setStyleName("sb-show-qr");
      qr.addClickHandler(e -> {
        if (TicketLink.isActive(data)) new ShareQrPage(data).show();
        else renderDetail(null);
      });
      actions.add(qr);
    }
    body.add(label(msg.info(), "nb-section"));
    if (data.getCreationDate() != null) row(msg.creationDate(), date(data.getCreationDate()));
    row(msg.expires(), end(data));
    if (data.getNbAccess() != null) row(TicketDTO.supportsDownloadLimit(data.getSharedObjectType()) ?
        msg.downloads() : msg.nbAccess(), count(data));
    row(msg.protection(), data.isCodeProtected() ? msg.byCode() : msg.unprotectedLink());
  }
}
