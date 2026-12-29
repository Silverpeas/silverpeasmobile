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

package org.silverpeas.mobile.client.apps.resourcesManager;

import org.silverpeas.mobile.client.apps.resourcesManager.pages.ReservationPage;
import org.silverpeas.mobile.client.common.navigation.PageHistory;
import org.silverpeas.mobile.client.common.Notification;
import com.google.gwt.core.client.GWT;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.AbstractNavigationEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationAppInstanceChangedEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationEventHandler;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationShowContentEvent;
import org.silverpeas.mobile.client.apps.resourcesManager.events.app.*;
import org.silverpeas.mobile.client.apps.resourcesManager.pages.ReservationSelectionPage;
import org.silverpeas.mobile.client.apps.resourcesManager.pages.ResourcesManagerPage;
import org.silverpeas.mobile.client.apps.resourcesManager.resources.ResourcesManagerMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.shared.dto.navigation.Apps;
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;
import org.silverpeas.mobile.shared.dto.reservations.ReservationDTO;
import org.silverpeas.mobile.shared.dto.reservations.ResourceDTO;

import java.util.List;

public class ResourcesManagerApp extends App
    implements ResourcesManagerAppEventHandler, NavigationEventHandler {

  private ResourcesManagerMessages msg;

  public ResourcesManagerApp() {
    super();
    msg = GWT.create(ResourcesManagerMessages.class);
    EventBus.getInstance().addHandler(AbstractResourcesManagerAppEvent.TYPE, this);
    EventBus.getInstance().addHandler(AbstractNavigationEvent.TYPE, this);
  }

  public void start() {
    // always start
  }

  @Override
  public void stop() {
    // nevers stop
  }

  @Override
  public void appInstanceChanged(final NavigationAppInstanceChangedEvent event) {
    if (event.getInstance().getType().equals(Apps.resourcesManager.name())) {
      setApplicationInstance(event.getInstance());

      long from = System.currentTimeMillis();
      long until = from + ResourcesManagerPage.windowDays() * 86400000L;
      RestMethodCallbackOnlineOnly<List<ReservationDTO>> action = new RestMethodCallbackOnlineOnly<List<ReservationDTO>>() {
        @Override
        public void attempt() {
          super.attempt();
          ServicesLocator.getServiceResourcesManager().getMyReservations(event.getInstance().getId(), from, until, this);
        }

        @Override
        public void onSuccess(final RestMethod method, final List<ReservationDTO> reservationDTOS) {
          super.onSuccess(method, reservationDTOS);
          ResourcesManagerPage page = new ResourcesManagerPage();
          page.setApp(ResourcesManagerApp.this);
          page.setApplicationRoot(true);
          page.setPageTitle(event.getInstance().getLabel());
          page.setData(reservationDTOS, until);
          setMainPage(page);
          page.show();
        }
      };
      action.attempt();
    }
  }

  @Override
  public void showContent(final NavigationShowContentEvent event) {
    if (event.getContent().getInstanceId() == null || !event.getContent().getInstanceId().startsWith(Apps.resourcesManager.name())) return;
    if ("Component".equals(event.getContent().getType())) {
      new RestMethodCallbackOnlineOnly<ApplicationInstanceDTO>() {
        @Override
        public void attempt() {
          super.attempt();
          ServicesLocator.getServiceNavigation().getApp(event.getContent().getInstanceId(),
              event.getContent().getId(), event.getContent().getType(), this);
        }

        @Override
        public void onSuccess(RestMethod method, ApplicationInstanceDTO instance) {
          super.onSuccess(method, instance);
          if (instance != null) appInstanceChanged(new NavigationAppInstanceChangedEvent(instance));
        }
      }.attempt();
    }
  }

  @Override
  public void addReservation(AddReservationEvent event) {
    ReservationPage page = (ReservationPage) PageHistory.getInstance().getCurrent();
    available(event.getData(), page, null);
  }

  private void available(ReservationDTO draft, ReservationPage form, ReservationSelectionPage current) {
    new RestMethodCallbackOnlineOnly<List<ResourceDTO>>() {
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceResourcesManager().getAvailableResources(
            getApplicationInstance().getId(), draft, this);
      }
      public void onSuccess(RestMethod method, List<ResourceDTO> resources) {
        super.onSuccess(method, resources);
        if (form != null) {
          form.ready();
          if (!form.isVisible()) return;
          ReservationSelectionPage page = new ReservationSelectionPage(draft, form.fromDetail());
          page.setResources(resources);
          page.show();
        } else if (current.isVisible()) {
          current.setResources(resources);
        }
      }
      public void onFailure(RestMethod method, Throwable t) {
        if (form != null) form.ready(); else current.ready();
        if (method.getStatusCode() == 400) {
          Notification.activityStop();
          Snackbar.showWithCloseButton(msg.invalid(), Snackbar.WARNING);
        } else super.onFailure(method, t);
      }
    }.attempt();
  }

  @Override
  public void saveReservation(SaveReservationEvent event) {
    ReservationSelectionPage page = (ReservationSelectionPage) PageHistory.getInstance().getCurrent();
    ResourcesManagerPage list = (ResourcesManagerPage) getMainPage();
    new RestMethodCallbackOnlineOnly<ReservationDTO>() {
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceResourcesManager().saveReservation(
            getApplicationInstance().getId(), event.getData(), this);
      }
      public void onSuccess(RestMethod method, ReservationDTO saved) {
        super.onSuccess(method, saved);
        if (page.isVisible()) page.back(page.depth());
        list.saved(saved);
        if (saved.isNotificationFailed()) Snackbar.showWithCloseButton(msg.notifyError(), Snackbar.WARNING);
        else Snackbar.show(msg.saved(), Snackbar.DELAY, Snackbar.INFO);
      }
      public void onFailure(RestMethod method, Throwable t) {
        if (method.getStatusCode() == 409) {
          Notification.activityStop();
          Snackbar.showWithCloseButton(msg.conflict(), Snackbar.WARNING);
          if (page.isVisible()) available(event.getData(), null, page);
        } else {
          page.ready();
          if (method.getStatusCode() == 400) {
            Notification.activityStop();
            Snackbar.showWithCloseButton(msg.invalid(), Snackbar.WARNING);
          } else super.onFailure(method, t);
        }
      }
    }.attempt();
  }

  @Override
  public void deleteReservation(DeleteReservationEvent event) {
    ResourcesManagerPage list = (ResourcesManagerPage) getMainPage();
    org.silverpeas.mobile.client.components.base.PageContent detail = PageHistory.getInstance().getCurrent();
    new RestMethodCallbackOnlineOnly<Void>() {
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceResourcesManager().deleteReservation(
            getApplicationInstance().getId(), event.getData(), this);
      }
      public void onSuccess(RestMethod method, Void unused) {
        super.onSuccess(method, unused);
        if (detail.isVisible()) detail.back();
        list.deleted(event.getData());
        Snackbar.show(msg.deleted(), Snackbar.DELAY, Snackbar.INFO);
      }
    }.attempt();
  }
}
