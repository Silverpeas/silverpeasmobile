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

package org.silverpeas.mobile.client.common.network.rest;

import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.Window;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.Notification;
import org.silverpeas.mobile.client.common.event.ErrorEvent;
import org.silverpeas.mobile.client.common.network.NetworkHelper;
import org.silverpeas.mobile.client.common.storage.CacheStorageHelper;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.resources.ApplicationMessages;

/**
 * @author: svu
 */
public abstract class RestMethodCallbackOnlineOnly<T> implements RestCallback<T> {

  private static ApplicationMessages msg = GWT.create(ApplicationMessages.class);
  private boolean relogin = true;

  /** Pages with their own progress indicator may keep input available during a request. */
  protected boolean useGlobalActivity() {
    return true;
  }

  public void attempt() {
    if (useGlobalActivity()) Notification.activityStart();
    NetworkHelper.updateConnexionIndicator();
  }

  public void setRelogin(boolean relogin) {
    this.relogin = relogin;
  }

  @Override
  public void onFailure(RestMethod method, Throwable t) {
    if (useGlobalActivity()) Notification.activityStop();
    if (method.getStatusCode() == 403 || method.getStatusCode() == 401) {
      // Session expired, need to re-authent
      if (SpMobil.isSSO()) {
        Window.Location.assign(ResourcesManager.getSSOPath());
      } else {
        if (relogin) {
          SpMobil.getInstance().loadIds(new Command() {
            @Override
            public void execute() {
              attempt();
            }
          });
        }
      }
    } else if (method.getStatusCode() == 404) {
      Snackbar.showWithCloseButton(msg.notfoundError(), Snackbar.INFO);
    } else {
      if (NetworkHelper.needToGoOffine(t)) {
        // Lost connexion during requesting
        GWT.log(method.getHTTPMethod() + " " + method.getUrl());
        if (!"GET".equals(method.getHTTPMethod()) ||
            !CacheStorageHelper.offerRetry(method.getUrl(), this::attempt)) {
          Notification.alert(msg.needToBeOnline());
        }
      } else {
        EventBus.getInstance().fireEvent(new ErrorEvent(t));
      }
    }
  }

  @Override
  public void onSuccess(RestMethod method, T result) {
    if (useGlobalActivity()) Notification.activityStop();
  }
}
