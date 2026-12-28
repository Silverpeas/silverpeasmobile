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

package org.silverpeas.mobile.client.components.base;

import com.google.gwt.core.client.GWT;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.ui.Composite;
import com.google.gwt.user.client.ui.HTMLPanel;
import com.google.gwt.user.client.ui.Widget;
import com.google.gwt.user.client.ui.Label;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.client.resources.ApplicationResources;

public class PageFooter extends Composite {
  interface PageFooterUiBinder extends UiBinder<Widget, PageFooter> {}

  @UiField protected HTMLPanel footer;

  private final Label offline = new Label();

  public PageFooter() {
    PageFooterUiBinder binder = GWT.create(PageFooterUiBinder.class);
    initWidget(binder.createAndBindUi(this));
    footer.getElement().setId("navigation-footer");
    ApplicationResources resources = GWT.create(ApplicationResources.class);
    resources.css().ensureInjected();
    ApplicationMessages messages = GWT.create(ApplicationMessages.class);
    offline.setText(messages.offlineMode());
    offline.setStyleName(resources.css().offline());
    offline.getElement().setAttribute("role", "status");
    offline.setVisible(false);
    footer.add(offline);
  }

  void setOffline(boolean visible) {
    offline.setVisible(visible);
  }

  void render(NavigationPreferences navigation) {
    footer.clear();
    footer.add(offline);
    for (String id : navigation.footer) {
      footer.add(navigation.anchor(id, false));
    }
  }

  public int getHeight() {
    return footer.getOffsetHeight();
  }
}
