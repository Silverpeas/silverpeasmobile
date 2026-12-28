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

package org.silverpeas.mobile.client.apps.favorites;


import org.silverpeas.mobile.client.apps.favorites.events.app.*;
import org.silverpeas.mobile.client.apps.favorites.events.pages.FavoritesLoadedEvent;
import org.silverpeas.mobile.client.apps.favorites.pages.FavoriteEditor;
import org.silverpeas.mobile.client.apps.favorites.pages.FavoritesPage;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.AbstractNavigationEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationAppInstanceChangedEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationEventHandler;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationShowContentEvent;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.common.event.ErrorEvent;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;

import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.MyLinkCategoryDTO;
import org.silverpeas.mobile.shared.dto.MyLinkDTO;
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;

import java.util.Collections;
import java.util.List;

public class FavoritesApp extends App implements FavoritesAppEventHandler, NavigationEventHandler {

    private int generation;

    public FavoritesApp(){
        super();

        EventBus.getInstance().addHandler(AbstractFavoritesAppEvent.TYPE, this);
        EventBus.getInstance().addHandler(AbstractNavigationEvent.TYPE, this);
    }

    public void start(){
      // no "super.start(lauchingPage);" this apps is used in another apps
    }

    @Override
    public void stop() {
      // never stop
    }

    @Override
    public void loadFavorites(final FavoritesLoadEvent event) {
        int request = ++generation;
        RestMethodCallbackOnlineOnly<?> action = new RestMethodCallbackOnlineOnly<List<MyLinkCategoryDTO>>() {
            @Override
            public void attempt() {
                super.attempt();
                ServicesLocator.getServiceMyLinks().getMyCategories(this);
            }

            @Override
            public void onSuccess(final RestMethod method, List<MyLinkCategoryDTO> categories) {
                super.onSuccess(method, categories);
                if (request == generation) loadMyLinks(categories, request);
            }
        };
        action.attempt();
    }
    private void loadMyLinks(List<MyLinkCategoryDTO> categories, int request) {
        RestMethodCallbackOnlineOnly<?> action = new RestMethodCallbackOnlineOnly<List<MyLinkDTO>>() {
          @Override
          public void onSuccess(final RestMethod method, final List<MyLinkDTO> links) {
            super.onSuccess(method, links);
            if (request != generation) return;
            Collections.sort(links, (a, b) -> a.getPosition().compareTo(b.getPosition()));
            EventBus.getInstance().fireEvent(new FavoritesLoadedEvent(categories, links));
          }

          @Override
          public void attempt() {
            super.attempt();
            ServicesLocator.getServiceMyLinks().getMyLinks(this);
          }
        };
        action.attempt();
    }

  @Override
  public void addFavorite(final AddFavoriteEvent event) {
    MyLinkDTO dto = new MyLinkDTO();
    dto.setName(event.getDescription());
    if (ContentsTypes.Folder.name().equals(event.getObjectType())) {
      dto.setUrl("/Topic/" + event.getObjectId() + "?ComponentId=" + event.getInstanceId());
    } else if (ContentsTypes.Album.name().equals(event.getObjectType())) {
      dto.setUrl("/Rgallery/" + event.getInstanceId() + "/ViewAlbum?Id=" + event.getObjectId());
    } else {
      dto.setUrl("/" + event.getObjectType() + "/" + event.getObjectId());
    }
    FavoriteEditor.add(dto);
  }

  @Override
  public void gotoApp(final GotoAppEvent event) {

      RestMethodCallbackOnlineOnly<?> action = new RestMethodCallbackOnlineOnly<ApplicationInstanceDTO>() {
        @Override
        public void attempt() {
          super.attempt();
          ServicesLocator.getServiceNavigation().getApp(event.getInstanceId(), null, null, this);
        }
        @Override
        public void onFailure(final RestMethod method, final Throwable t) {
          super.onFailure(method, t);
          EventBus.getInstance().fireEvent(new ErrorEvent(t));
        }

        @Override
        public void onSuccess(final RestMethod method, final ApplicationInstanceDTO applicationInstanceDTO) {
          super.onSuccess(method, applicationInstanceDTO);
          EventBus.getInstance().fireEvent(new NavigationAppInstanceChangedEvent(applicationInstanceDTO));
        }
      };
      action.attempt();
  }

  @Override
  public void deleteFavorites(FavoritesDeleteEvent event) {
    new RestMethodCallbackOnlineOnly<Void>() {
      private int index;

      @Override public void attempt() {
        super.attempt();
        int id = event.getSelection().get(index).getLinkId().intValue();
        ServicesLocator.getServiceMyLinks().deleteLink(String.valueOf(id), this);
      }

      @Override public void onSuccess(RestMethod method, Void result) {
        super.onSuccess(method, result);
        if (++index < event.getSelection().size()) attempt();
        else loadFavorites(new FavoritesLoadEvent());
      }

      @Override public void onFailure(RestMethod method, Throwable error) {
        super.onFailure(method, error);
        if (method.getStatusCode() != 401 && method.getStatusCode() != 403) {
          loadFavorites(new FavoritesLoadEvent());
        }
      }
    }.attempt();
  }

    @Override
  public void appInstanceChanged(final NavigationAppInstanceChangedEvent event) { /* only one instance */ }

  @Override
  public void showContent(final NavigationShowContentEvent event) {
    if (event.getContent().getType().equals(ContentsTypes.Favortis.toString())) {
      FavoritesPage page = new FavoritesPage();
      setMainPage(page);
      page.show();
    }
  }
}
