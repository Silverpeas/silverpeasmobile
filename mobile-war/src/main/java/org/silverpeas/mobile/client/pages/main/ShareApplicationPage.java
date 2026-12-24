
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

package org.silverpeas.mobile.client.pages.main;

import com.google.gwt.dom.client.Element;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import org.silverpeas.mobile.client.apps.sharesbox.TicketLink;
import org.silverpeas.mobile.client.common.network.NetworkHelper;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.resources.ApplicationMessages;

public class ShareApplicationPage extends PageContent {
  public ShareApplicationPage(ApplicationMessages msg) {
    setPageTitle(msg.shareApplication());
    FlowPanel page = new FlowPanel();
    page.setStyleName("content share-application");
    initWidget(page);

    // Share only the entry point, never the current query, session or route.
    String url = NetworkHelper.getHostname() + "/silverpeas/spmobile/spmobil.jsp";
    Label hint = new Label(msg.shareAppHint());
    hint.setStyleName("share-app-hint");
    page.add(hint);
    drawCode(page.getElement(), url, msg.shareAppHint());
    TicketLink.showApplicationLink(page.getElement(), url, msg.shareAppCopy(),
        msg.shareAppLink(), msg.shareAppCopyFailed());
  }

  private static native void drawCode(Element page, String url, String hint) /*-{
    if ($wnd.drawAppQR) $wnd.drawAppQR(page, url, hint);
  }-*/;
}
