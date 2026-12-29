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

package org.silverpeas.mobile.client.components;

import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.TextBox;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.client.resources.ApplicationResources;

/** Clear a local search through the same input event as typing. */
public final class SearchField {
  private static final ApplicationResources icons = GWT.create(ApplicationResources.class);
  private static final ApplicationMessages msg = GWT.create(ApplicationMessages.class);

  private SearchField() {}

  public static FlowPanel wrap(TextBox input) {
    FlowPanel field = new FlowPanel();
    field.add(input);
    attach(field, input);
    return field;
  }

  public static void attach(FlowPanel field, TextBox input) {
    field.addStyleName("search-field");
    Button clear = new Button();
    clear.setHTML(icons.directoryClear().getText());
    clear.setStyleName("search-clear");
    clear.getElement().setAttribute("type", "button");
    clear.getElement().setAttribute("aria-label", msg.clearSearch());
    clear.addClickHandler(e -> {
      if (!input.isEnabled()) return;
      input.setText("");
      notifyInput(input.getElement());
      input.setFocus(true);
    });
    field.add(clear);
  }

  private static native void notifyInput(com.google.gwt.dom.client.Element input) /*-{
    input.dispatchEvent(new $wnd.Event("input", {bubbles:true}));
  }-*/;
}
