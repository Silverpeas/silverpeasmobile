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

package org.silverpeas.mobile.client.common;

import com.google.gwt.dom.client.Document;
import com.google.gwt.core.client.GWT;
import org.silverpeas.mobile.client.common.event.ErrorEvent;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.common.event.ErrorEventHandler;
import org.silverpeas.mobile.client.common.event.ExceptionEvent;
import org.silverpeas.mobile.client.pages.error.ErrorPage;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import com.google.gwt.user.client.rpc.StatusCodeException;
import org.silverpeas.mobile.shared.exceptions.AuthenticationException;


public class ErrorManager implements ErrorEventHandler {

  private final ApplicationMessages msg = GWT.create(ApplicationMessages.class);
  private boolean displaying;

  public void install() {
    EventBus.getInstance().addHandler(ExceptionEvent.TYPE, this);
    GWT.setUncaughtExceptionHandler(t -> onError(new ErrorEvent(t)));
    listen();
  }

  private native void listen() /*-{
    var self = this;
    if ($wnd.spErrors) $wnd.spErrors.listen($entry(function() {
      self.@org.silverpeas.mobile.client.common.ErrorManager::scriptError()();
    }));
  }-*/;

  private void scriptError() {
    onError(new ErrorEvent(new RuntimeException("JavaScript")));
  }

  @Override
  public void onError(ExceptionEvent event) {
    if (displaying || "error".equals(Document.get().getBody().getId())) return;
    Throwable cause = event.getException();
    Notification.activityStop();
    Notification.progressStop();
    if (cause instanceof StatusCodeException && ((StatusCodeException) cause).getStatusCode() == 0) {
      Notification.alert(msg.needToBeOnline());
      return;
    }
    displaying = true;
    try {
      String message = null;
      if (cause instanceof AuthenticationException) {
        AuthenticationException.AuthenticationError code = ((AuthenticationException) cause).getError();
        message = msg.badAuthentification();
        if (code == AuthenticationException.AuthenticationError.LoginNotAvailable) {
          message = msg.badLoginOrPassword();
        } else if (code == AuthenticationException.AuthenticationError.PwdNotAvailable) {
          message = msg.badPassword();
        }
      }
      ErrorPage page = new ErrorPage();
      SpMobil.showFullScreen(page, false, "ui-panel-wrapper", "error");
      page.display(message, cause);
    } finally {
      displaying = false;
    }
  }
}
