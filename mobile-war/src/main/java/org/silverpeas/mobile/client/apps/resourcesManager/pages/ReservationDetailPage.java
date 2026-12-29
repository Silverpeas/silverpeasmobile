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
import org.silverpeas.mobile.client.apps.resourcesManager.pages.widgets.DeleteReservationButton;
import org.silverpeas.mobile.client.components.base.ActionItem;
import org.silverpeas.mobile.client.components.base.ActionsMenu;

public class ReservationDetailPage extends BookingPage {
  private ReservationDTO data;

  public ReservationDetailPage() {
    setPageTitle(msg.titleDetail());
  }

  public void setData(ReservationDTO item) {
    data = item;
    FlowPanel heading = panel("bk-block");
    heading.add(label(item.getEvenement(), "bk-title"));
    heading.add(statusLabel(item));
    body.add(heading);
    FlowPanel dates = panel("bk-block");
    dates.add(label(day(start(item)), "bk-date"));
    dates.add(label(range(item), "bk-clock"));
    body.add(dates);
    body.add(label(msg.resourcesBooked(), "bk-section"));
    for (ResourceDTO res : item.getResources()) {
      FlowPanel row = panel("bk-block");
      row.add(label(res.getName(), "bk-strong"));
      if (res.getDescription() != null) row.add(label(res.getDescription(), "bk-muted"));
      row.add(label(status(res.getReservationStatus()), "bk-state bk-" + res.getReservationStatus()));
      body.add(row);
    }
    if (item.getReason() != null && !item.getReason().trim().isEmpty()) {
      body.add(label(msg.reason(), "bk-section"));
      body.add(label(item.getReason(), "bk-block bk-text"));
    }
    Date now = new Date();
    if (start(item).after(now)) addActionMenu(new Action("editBooking", msg.edit(),
        () -> new ReservationPage(data, true).show()));
    addActionMenu(new Action("duplicateBooking", msg.duplicate(),
        () -> new ReservationPage(data, false).show()));
    if (end(item).after(now)) {
      DeleteReservationButton delete = new DeleteReservationButton();
      delete.setData(item);
      addActionMenu(delete);
    }
  }

  private static class Action extends ActionItem {
    Action(String id, String text, Runnable action) {
      setId(id);
      HTMLPanel item = new HTMLPanel("li", "");
      Anchor link = new Anchor(text, "#");
      link.setStyleName("");
      link.addClickHandler(e -> {
        e.preventDefault();
        ActionsMenu.close(getElement());
        action.run();
      });
      item.add(link);
      initWidget(item);
    }
  }
}
