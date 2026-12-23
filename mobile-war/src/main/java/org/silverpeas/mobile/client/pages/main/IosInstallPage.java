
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

import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.resources.ApplicationMessages;

public class IosInstallPage extends PageContent {
  public IosInstallPage(ApplicationMessages msg) {
    setPageTitle(msg.installation());
    FlowPanel guide = new FlowPanel();
    guide.setStyleName("content ios-install");
    initWidget(guide);
    guide.add(step(1, "share", msg.installShare(), msg.installShareHelp()));
    guide.add(step(2, "home", msg.installHome(), msg.installHomeHelp()));
    guide.add(step(3, "add", msg.installAdd(), msg.installAddHelp()));
    Label finish = new Label(msg.installFinish());
    finish.setStyleName("install-finish");
    guide.add(finish);
  }

  private FlowPanel step(int number, String icon, String title, String text) {
    FlowPanel row = new FlowPanel();
    row.setStyleName("install-step install-" + icon);
    Label heading = new Label(number + ". " + title);
    heading.setStyleName("install-heading");
    heading.getElement().setAttribute("role", "heading");
    heading.getElement().setAttribute("aria-level", "2");
    row.add(heading);
    row.add(new Label(text));
    return row;
  }
}
