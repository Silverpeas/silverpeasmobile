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

package org.silverpeas.mobile.client.pages.error;

import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.core.client.GWT;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import com.google.gwt.user.client.ui.HTMLPanel;
import org.silverpeas.mobile.client.apps.documents.pages.GedNavigationPage;
import org.silverpeas.mobile.client.apps.documents.pages.PublicationPage;
import org.silverpeas.mobile.client.apps.navigation.pages.NavigationPage;
import org.silverpeas.mobile.client.common.AuthentificationManager;
import org.silverpeas.mobile.client.components.base.PageContent;

public class ErrorPage extends HTMLPanel {
  public ErrorPage() {
    super("");
    setStyleName("sp-error");
    Button reload = new Button(ResourcesManager.getLabel("error.report.restart"));
    reload.addClickHandler(event -> Window.Location.reload());
    add(reload);
  }

  public static native void resetHistory() /*-{
    if ($wnd.spErrors) $wnd.spErrors.reset();
  }-*/;

  public static void navigate(PageContent page) {
    String component = null;
    if (page.getApp() != null && page.getApp().getApplicationInstance() != null) {
      component = page.getApp().getApplicationInstance().getId();
    }
    String space = page instanceof NavigationPage ? ((NavigationPage) page).getRootSpaceId() : null;
    String folder = page instanceof GedNavigationPage ? ((GedNavigationPage) page).getRootTopicId() : null;
    String publication = page instanceof PublicationPage ? ((PublicationPage) page).getPublicationId() : null;
    record(page.getClass().getName(), component, space, folder, publication);
  }

  private static native void record(String name, String component, String space, String folder,
      String publication) /*-{
    if ($wnd.spErrors) $wnd.spErrors.navigate(name, component, space, folder, publication);
  }-*/;

  public static native void interaction(String action, String id) /*-{
    if ($wnd.spErrors && $wnd.spErrors.interaction) $wnd.spErrors.interaction(action, id);
  }-*/;

  public static native void location(String kind, String id, String component) /*-{
    if ($wnd.spErrors) $wnd.spErrors.location(kind, id, component);
  }-*/;

  public void display(String message, Throwable cause) {
    StringBuilder trace = new StringBuilder();
    // Only the diagnostic formatter may select a safe message for the report.
    String exceptionMessage = cause == null ? null : cause.getMessage();
    for (int i = 0; i < 5 && cause != null; i++, cause = cause.getCause()) {
      trace.append(cause.getClass().getName()).append("\n");
      for (StackTraceElement frame : cause.getStackTrace()) {
        if (trace.length() > 16000) break;
        trace.append(" at ").append(frame).append("\n");
      }
    }
    render(getElement(), message, trace.toString(), GWT.getPermutationStrongName(),
        AuthentificationManager.getInstance().getHeader(AuthentificationManager.XSilverpeasSession),
        exceptionMessage);
  }

  private static native void render(com.google.gwt.dom.client.Element root, String message,
      String trace, String permutation, String session, String exceptionMessage) /*-{
    if ($wnd.spErrors) $wnd.spErrors.render(root, message, trace, permutation, session, exceptionMessage);
  }-*/;
}
