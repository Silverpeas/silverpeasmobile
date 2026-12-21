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

package org.silverpeas.mobile.client.apps.navigation.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.ui.*;
import elemental2.core.JsArray;
import jsinterop.base.Js;
import jsinterop.base.JsPropertyMap;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.shared.services.rest.ServiceCommunity;

final class CommunityPanel extends FlowPanel {
  private final ApplicationMessages msg = GWT.create(ApplicationMessages.class);
  private final ServiceCommunity service;
  private final Runnable refresh;

  CommunityPanel(String id, Runnable refresh) {
    this.refresh = refresh;
    service = new ServiceCommunity(id);
    setStyleName("community-panel");
    getElement().setAttribute("aria-live", "polite");
    load();
  }

  private Button button(String text, Runnable action) {
    Button button = new Button();
    button.setStyleName("btn-validate ui-link");
    button.setText(text);
    button.addClickHandler(event -> action.run());
    add(button);
    return button;
  }

  private void load() {
    clear();
    add(new Label(msg.communityLoading()));
    service.details(new RestCallback<JsPropertyMap<Object>>() {
      public void onFailure(RestMethod method, Throwable error) {
        failed();
      }

      public void onSuccess(RestMethod method, JsPropertyMap<Object> data) {
        render(data);
      }
    });
  }

  private void failed() {
    clear();
    add(new Label(msg.communityError()));
    button(msg.communityReload(), refresh);
  }

  private RestCallback<Void> saving() {
    clear();
    add(new Label(msg.communityLoading()));
    return new RestCallback<Void>() {
      public void onSuccess(RestMethod method, Void result) {
        if (isAttached()) refresh.run();
      }

      public void onFailure(RestMethod method, Throwable error) {
        failed();
      }
    };
  }

  private void render(JsPropertyMap<Object> data) {
    clear();
    String charter = (String) data.get("charter");
    if (data.get("presentation") != null) add(new HTML((String) data.get("presentation")));
    if (charter != null) {
      Anchor link = new Anchor(msg.communityCharter(), charter, "_blank");
      link.getElement().setAttribute("rel", "noopener noreferrer");
      add(link);
    }
    if ("COMMITTED".equals(data.get("status"))) {
      add(new Label(msg.communityMember()));
      if (data.get("reasons") != null) button(msg.communityLeave(), () -> leaveForm(data));
    } else if ("PENDING".equals(data.get("status"))) {
      add(new Label(msg.communityPending()));
      button(msg.communityReload(), refresh);
    } else if ("NONE".equals(data.get("status"))) {
      CheckBox consent = new CheckBox(msg.communityAccept());
      if (charter != null) add(consent);
      Button join = button(msg.communityJoin(), () -> service.join(charter, saving()));
      join.setEnabled(charter == null);
      consent.addValueChangeHandler(event -> join.setEnabled(event.getValue()));
    }
  }

  private void leaveForm(JsPropertyMap<Object> data) {
    clear();
    add(new Label(msg.communityReason()));
    ListBox reason = new ListBox();
    reason.setStyleName("ui-input-text ui-body-inherit");
    reason.getElement().setAttribute("aria-label", msg.communityReason());
    JsArray<String> reasons = Js.uncheckedCast(data.get("reasons"));
    for (int i = 0; i < reasons.length; i++) reason.addItem(reasons.getAt(i));
    add(reason);
    TextArea message = new TextArea();
    message.setStyleName("ui-input-text ui-body-inherit");
    message.getElement().setAttribute("placeholder", msg.communityMessage());
    message.getElement().setAttribute("aria-label", msg.communityMessage());
    add(message);
    CheckBox contact = new CheckBox(msg.communityContact());
    add(contact);
    button(msg.communityConfirm(), () -> service.leave(reason.getSelectedIndex(),
        message.getText(), contact.getValue(), saving())).setEnabled(reasons.length > 0);
    button(msg.cancelBtnLabel(), () -> render(data)).setStyleName("ui-btn");
  }
}
