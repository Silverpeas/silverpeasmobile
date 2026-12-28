/*
 * Copyright (C) 2000 - 2026 Silverpeas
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

package org.silverpeas.mobile.client.apps.contacts;

import org.silverpeas.mobile.client.apps.contacts.events.app.*;
import org.silverpeas.mobile.client.apps.contacts.events.pages.ContactsLoadedEvent;
import org.silverpeas.mobile.client.apps.contacts.pages.ContactPage;
import org.silverpeas.mobile.client.apps.contacts.pages.ContactsPage;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.AbstractNavigationEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationAppInstanceChangedEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationEventHandler;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationShowContentEvent;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import org.silverpeas.mobile.shared.dto.contact.ContactFilters;

import java.util.List;

public class ContactsApp extends App implements ContactsAppEventHandler, NavigationEventHandler {


  public ContactsApp() {
    super();
    EventBus.getInstance().addHandler(AbstractContactsAppEvent.TYPE, this);
    EventBus.getInstance().addHandler(AbstractNavigationEvent.TYPE, this);
  }

  public void start() {
    // no "super.start(lauchingPage);" this apps is used in another apps
  }

  @Override
  public void stop() {
    // never stop
  }

  @Override
  public void loadContacts(final ContactsLoadEvent event) {
    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<List<DetailUserDTO>>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceContact()
            .getContacts(event.getType(), event.getFilter(), event.getPageSize(),
                event.getStartIndex(), this);
      }

      @Override
      public void onSuccess(final RestMethod method, final List<DetailUserDTO> result) {
        super.onSuccess(method, result);
        String count = method.getHeaders() == null ? null : method.getHeaders().get("X-Total-Count");
        int total = count == null ? -1 : Integer.parseInt(count);
        EventBus.getInstance().fireEvent(new ContactsLoadedEvent(event, result, total));
      }

      @Override
      public void onFailure(RestMethod method, Throwable t) {
        super.onFailure(method, t);
        EventBus.getInstance().fireEvent(new ContactsLoadedEvent(event, null, -1));
      }
    };
    action.attempt();
  }

  @Override
  public void loadContact(ContactLoadEvent event) {
    PageContent source = getMainPage();
    RestMethodCallbackOnlineOnly<DetailUserDTO> action = new RestMethodCallbackOnlineOnly<DetailUserDTO>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceContact().getContact(event.getUserId(), event.getInstance(), this);
      }

      @Override
      public void onSuccess(RestMethod method, DetailUserDTO detailUserDTO) {
        super.onSuccess(method, detailUserDTO);
        if (source == null || !source.isVisible()) return;
        ContactPage page = new ContactPage();
        page.setData(detailUserDTO);
        page.show();
      }
    };
    action.attempt();
  }

  @Override
  public void loadContactsFiltered(final ContactsFilteredLoadEvent event) {
    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<List<DetailUserDTO>>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceContact()
            .getContactsFiltered(event.getType(), event.getFilter(), this);
      }

      @Override
      public void onSuccess(final RestMethod method, final List<DetailUserDTO> result) {
        super.onSuccess(method, result);
        ContactsPage page = new ContactsPage();
        setMainPage(page);
        page.setRestrictedContacts(result);
        ContactsApp.super.start();
      }
    };
    action.attempt();
  }

  @Override
  public void appInstanceChanged(
      final NavigationAppInstanceChangedEvent event) { /* only one instance */ }

  @Override
  public void showContent(final NavigationShowContentEvent event) {
    if (event.getContent().getType().equals(ContentsTypes.Contacts.toString())) {

      RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<ContactFilters>() {
        @Override
        public void attempt() {
          super.attempt();
          ServicesLocator.getServiceContact().hasContacts(this);
        }

        @Override
        public void onSuccess(final RestMethod method, final ContactFilters result) {
          super.onSuccess(method, result);
          ContactsPage page = new ContactsPage();
          setMainPage(page);
          ContactsApp.super.start();
          page.init(result);
        }
      };
      action.attempt();
    }
  }
}
