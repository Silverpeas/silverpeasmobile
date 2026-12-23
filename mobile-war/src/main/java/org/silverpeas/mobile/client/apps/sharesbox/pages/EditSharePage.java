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
import com.google.gwt.user.client.Command;
import org.silverpeas.mobile.client.apps.sharesbox.SecurityCodeField;
import java.util.function.Consumer;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import com.google.gwt.user.client.ui.ListBox;
import com.google.gwt.user.client.ui.TextBox;
import org.silverpeas.mobile.client.apps.sharesbox.resources.ShareMessages;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;

public class EditSharePage extends PageContent {
  private final ShareMessages msg = GWT.create(ShareMessages.class);
  private final ListBox validity = new ListBox();
  private final TextBox end = new TextBox();
  private final TextBox limit = new TextBox();
  private final Label error = new Label();
  private final Button save = new Button(msg.save());
  private final TicketDTO ticket;
  private final Consumer<String> refresh;
  private final SecurityCodeField security;
  private final boolean attachment;

  public EditSharePage(TicketDTO ticket, Consumer<String> refresh) {
    this.ticket = ticket;
    this.refresh = refresh;
    attachment = TicketDTO.supportsDownloadLimit(ticket.getSharedObjectType());
    setPageTitle(msg.editTitle());
    FlowPanel form = new FlowPanel();
    form.setStyleName("content ui-body-a edit-share guard-unsaved");
    initWidget(form);
    form.add(new Label(ticket.getName()));
    validity.addItem(msg.permanent(), "0");
    validity.addItem(msg.temporary(), "1");
    validity.setStyleName("filter-list");
    validity.getElement().setAttribute("aria-label", msg.expires());
    validity.setSelectedIndex(ticket.getEndDate() == null ? 0 : 1);
    form.add(validity);
    Label hint = new Label(attachment ? msg.fileLimitHint() : msg.noLimitHint());
    form.add(hint);
    Label dateLabel = new Label(msg.expires());
    form.add(dateLabel);
    end.getElement().setAttribute("type", "date");
    end.getElement().setAttribute("aria-label", msg.expires());
    end.setText(ticket.getEndDateStr());
    form.add(end);
    Label limitLabel = new Label(msg.limit());
    form.add(limitLabel);
    limit.getElement().setAttribute("type", "number");
    limit.getElement().setAttribute("min", String.valueOf(Integer.parseInt(ticket.getNbAccess()) + 1));
    limit.getElement().setAttribute("inputmode", "numeric");
    limit.getElement().setAttribute("aria-label", msg.limit());
    if (Integer.parseInt(ticket.getNbAccessMax()) > 0) limit.setText(ticket.getNbAccessMax());
    form.add(limit);
    form.add(new Label(msg.nbAccess() + " : " + ticket.getNbAccess()));
    security = new SecurityCodeField(ticket.isCodeProtected());
    form.add(security);
    error.getElement().setAttribute("role", "alert");
    form.add(error);
    save.setStyleName("btn-validate ui-link");
    form.add(save);
    Command toggle = () -> {
      boolean temporary = validity.getSelectedIndex() == 1;
      hint.setVisible(!attachment || !temporary);
      end.setVisible(temporary);
      dateLabel.setVisible(temporary);
      limit.setVisible(temporary && attachment);
      limitLabel.setVisible(temporary && attachment);
      error.setText("");
    };
    toggle.execute();
    validity.addChangeHandler(event -> toggle.execute());
    save.addClickHandler(event -> submit());
  }

  private void submit() {
    TicketDTO request = new TicketDTO();
    request.setToken(ticket.getToken());
    request.setComponentId(ticket.getComponentId());
    request.setValidity(validity.getSelectedValue());
    if (validity.getSelectedIndex() == 1) {
      if (end.getText().isEmpty()) {
        error.setText(msg.invalidDate());
        return;
      }
      request.setEndDateStr(end.getText());
      if (attachment && !limit.getText().isEmpty()) {
        try {
          if (Integer.parseInt(limit.getText()) <= Integer.parseInt(ticket.getNbAccess())) {
            error.setText(msg.invalidLimit());
            return;
          }
        } catch (NumberFormatException e) {
          error.setText(msg.invalidLimit());
          return;
        }
        request.setNbAccessMax(limit.getText());
      }
    }
    if (!security.applyTo(request)) return;
    new RestMethodCallbackOnlineOnly<TicketDTO>() {
      @Override
      public void attempt() {
        super.attempt();
        save.setEnabled(false);
        ServicesLocator.getServiceDocuments().updateTicket(request, this);
      }

      @Override
      public void onFailure(RestMethod method, Throwable cause) {
        save.setEnabled(true);
        if (method.getStatusCode() == 400) {
          org.silverpeas.mobile.client.common.Notification.activityStop();
          error.setText(attachment ? msg.invalidDate() + " " + msg.invalidLimit() : msg.invalidDate());
        } else {
          super.onFailure(method, cause);
        }
      }

      @Override
      public void onSuccess(RestMethod method, TicketDTO updated) {
        super.onSuccess(method, updated);
        ticket.setEndDate(updated.getEndDate());
        ticket.setEndDateStr(updated.getEndDateStr());
        ticket.setNbAccess(updated.getNbAccess());
        ticket.setNbAccessMax(updated.getNbAccessMax());
        ticket.setValid(updated.getValid());
        ticket.setCodeProtected(updated.isCodeProtected());
        refresh.accept(EditSharePage.this.isVisible() ? request.getSecurityCode() : null);
        if (EditSharePage.this.isVisible()) back();
      }
    }.attempt();
  }
}
