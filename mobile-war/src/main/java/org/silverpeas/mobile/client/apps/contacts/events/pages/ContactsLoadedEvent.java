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

package org.silverpeas.mobile.client.apps.contacts.events.pages;

import org.silverpeas.mobile.shared.dto.DetailUserDTO;

import java.util.List;
import org.silverpeas.mobile.client.apps.contacts.events.app.ContactsLoadEvent;

public class ContactsLoadedEvent extends AbstractContactsPagesEvent {

  List<DetailUserDTO> listDetailUserDTO;

  private final ContactsLoadEvent request;
  private final int total;

  public ContactsLoadEvent getRequest() { return request; }
  public int getTotal() { return total; }

  public ContactsLoadedEvent(ContactsLoadEvent request, List<DetailUserDTO> listDetailUserDTO, int total) {
    this.request = request;
    this.total = total;
    this.listDetailUserDTO = listDetailUserDTO;
  }

  @Override
  protected void dispatch(ContactsPagesEventHandler handler) {
    handler.onContactsLoaded(this);
  }

  public List<DetailUserDTO> getListUserDetailDTO() {
    return listDetailUserDTO;
  }
}
