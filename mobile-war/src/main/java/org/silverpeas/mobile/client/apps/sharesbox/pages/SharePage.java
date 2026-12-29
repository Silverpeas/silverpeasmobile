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
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.ui.HTMLPanel;
import com.google.gwt.user.client.ui.Widget;
import org.silverpeas.mobile.client.apps.sharesbox.resources.ShareMessages;
import org.silverpeas.mobile.client.apps.sharesbox.TicketLink;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;

import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.safehtml.shared.SafeHtmlUtils;
import org.silverpeas.mobile.client.apps.sharesbox.events.pages.SharesDeletedEvent;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.components.base.ActionItem;
import org.silverpeas.mobile.client.components.base.ActionsMenu;

import java.util.Collections;
import java.util.List;
import java.util.Date;

public class SharePage extends PageContent {

  private static SharesBoxPageUiBinder uiBinder = GWT.create(SharesBoxPageUiBinder.class);

  @UiField(provided = true) protected ShareMessages msg = null;
  private TicketDTO data;

  @UiField
  HTMLPanel container;

  public static SharePage created(TicketDTO ticket, String code) {
    SharePage page = new SharePage();
    page.setPageTitle(page.msg.created());
    TicketLink.show(page.container.getElement(), ticket);
    TicketLink.showCode(page.container.getElement(), code);
    return page;
  }

  public void setData(TicketDTO ticket, Command refreshList) {
    data = ticket;
    setPageTitle(msg.shareOf() + " " + data.getName());
    addActionMenu(new MenuAction("edit-ticket", msg.edit(), () ->
        new EditSharePage(data, code -> {
          refreshList.execute();
          renderDetail();
          TicketLink.showCode(container.getElement(), code);
        }).show()));
    addActionMenu(new MenuAction("delete-ticket", msg.delete(), () ->
        Snackbar.showConfirmation(msg.confirmOne(), this::delete, null, false)).asDestructive());
    renderDetail();
  }

  private static class MenuAction extends ActionItem {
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

  private String row(String label, String value) {
    return "<div class='field-share'><span>" + SafeHtmlUtils.htmlEscape(label) +
        " : </span><span>" + SafeHtmlUtils.htmlEscape(value) + "</span></div>";
  }

  private void renderDetail() {
    DateTimeFormat fmt = DateTimeFormat.getFormat("dd/MM/yyyy");
    String end = data.getEndDate() == null ? msg.permanent() :
        fmt.format(DateTimeFormat.getFormat("yyyy-MM-dd").parse(data.getEndDateStr()));
    String count = data.getNbAccess();
    int limit = Integer.parseInt(data.getNbAccessMax());
    if (limit > 0) count += " / " + limit;
    boolean active = TicketLink.isActive(data);
    String status = msg.active();
    if (!active) {
      if (data.getEndDate() != null && Long.parseLong(data.getEndDate()) <= System.currentTimeMillis()) {
        status = msg.expired();
      } else if (limit > 0 && Integer.parseInt(data.getNbAccess()) >= limit) {
        status = msg.exhausted();
      } else {
        status = msg.unavailable();
      }
    }
    container.getElement().setInnerHTML("<div class='header-share'>" +
        row(msg.name(), data.getName()) +
        row(msg.creationDate(), fmt.format(new Date(Long.parseLong(data.getCreationDate())))) +
        "</div><div class='field-infos-share'>" + row(msg.expires(), end) +
        row(msg.protection(), data.isCodeProtected() ? msg.protectedLink() : msg.unprotectedLink()) +
        row(msg.nbAccess(), count) + row(msg.status(), status) + "</div>");
    if (active) TicketLink.show(container.getElement(), data);
  }

  interface SharesBoxPageUiBinder extends UiBinder<Widget, SharePage> {
  }

  public SharePage() {
    msg = GWT.create(ShareMessages.class);
    initWidget(uiBinder.createAndBindUi(this));
  }

  @Override
  public void stop() {
    super.stop();
  }
}