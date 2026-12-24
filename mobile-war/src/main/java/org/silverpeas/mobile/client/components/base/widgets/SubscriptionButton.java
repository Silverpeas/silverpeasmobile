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
 * Silverpeas's FLOSS exception, and it is also available here:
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

package org.silverpeas.mobile.client.components.base.widgets;

import com.google.gwt.core.client.GWT;
import com.google.gwt.core.client.Scheduler;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.user.client.ui.HTMLPanel;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineBackground;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.components.base.ActionItem;
import org.silverpeas.mobile.client.components.base.ActionsMenu;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.shared.services.rest.ServiceSubscription;

public final class SubscriptionButton extends ActionItem {
  private final ApplicationMessages msg = GWT.create(ApplicationMessages.class);
  private final ServiceSubscription service = ServicesLocator.getServiceSubscription();
  interface Binder extends UiBinder<HTMLPanel, SubscriptionButton> { }
  private static final Binder binder = GWT.create(Binder.class);
  @UiField Anchor link;
  private String instance;
  private Boolean subscribed;
  private boolean pending;
  private int generation;

  public SubscriptionButton() {
    initWidget(binder.createAndBindUi(this));
    setId("subscription");
    link.addClickHandler(event -> {
      ActionsMenu.close(getElement());
      if (pending || instance == null) return;
      if (subscribed == null) refresh();
      else update(!subscribed);
    });
  }

  public void init(String instanceId) {
    instance = instanceId;
    if (isAttached()) refresh();
  }

  @Override protected void onLoad() {
    super.onLoad();
    // The header can reattach the menu several times during a page transition.
    int ticket = ++generation;
    Scheduler.get().scheduleDeferred(() -> {
      if (ticket == generation && isAttached() && instance != null) refresh();
    });
  }

  @Override protected void onUnload() {
    generation++;
    super.onUnload();
  }

  private abstract class Request<T> extends RestMethodCallbackOnlineBackground<T> {
    final int ticket = ++generation;

    @Override public void attempt() {
      if (ticket != generation) return;
      pending = true;
      link.setText(msg.loading());
      super.attempt();
      send();
    }

    abstract void send();

    @Override public void onFailure(RestMethod method, Throwable error) {
      if (ticket != generation) return;
      if (method.getStatusCode() == 401) {
        super.onFailure(method, error);
        return;
      }
      pending = false;
      subscribed = null;
      link.setText(msg.retrySubscription());
      if (isAttached()) Snackbar.show(msg.retrySubscription(), Snackbar.DELAY, Snackbar.INFO);
    }

    void display(boolean value) {
      pending = false;
      subscribed = value;
      link.setText(value ? msg.unsubscribe() : msg.subscribe());
    }
  }

  private void refresh() {
    new Request<Boolean>() {
      @Override void send() { service.isSubscribed(instance, this); }
      @Override public void onSuccess(RestMethod method, Boolean value) {
        if (ticket == generation) display(Boolean.TRUE.equals(value));
      }
    }.attempt();
  }

  private void update(boolean value) {
    new Request<Void>() {
      @Override void send() { service.setSubscription(instance, value, this); }
      @Override public void onSuccess(RestMethod method, Void ignored) {
        if (ticket != generation) return;
        display(value);
        if (isAttached()) {
          Snackbar.show(value ? msg.subscribed() : msg.unsubscribed(), Snackbar.DELAY, Snackbar.INFO);
        }
      }
    }.attempt();
  }
}
