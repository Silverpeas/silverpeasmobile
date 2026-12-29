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

package org.silverpeas.mobile.client.apps.sharesbox;

import com.google.gwt.core.client.GWT;
import com.google.gwt.dom.client.Element;
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.CheckBox;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import com.google.gwt.user.client.ui.TextBox;
import org.silverpeas.mobile.client.apps.sharesbox.resources.ShareDefaults;
import org.silverpeas.mobile.client.apps.sharesbox.resources.ShareMessages;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;

public class SecurityCodeField extends FlowPanel {
  private static final ShareMessages msg = GWT.create(ShareMessages.class);
  private final CheckBox enabled = new CheckBox(msg.protect());
  private final TextBox input = new TextBox();
  private final Label error = new Label();
  private final boolean protectedTicket;

  public SecurityCodeField(boolean protectedTicket) {
    this.protectedTicket = protectedTicket;
    setStyleName("ticket-protection");
    add(enabled);
    FlowPanel fields = new FlowPanel();
    add(fields);
    enabled.setValue(protectedTicket);
    fields.setVisible(protectedTicket);
    enabled.addValueChangeHandler(event -> {
      fields.setVisible(event.getValue());
      error.setText("");
    });
    fields.add(new Label(protectedTicket ? msg.keepCode() : msg.sendSeparately()));
    input.setMaxLength(TicketDTO.MAX_CODE_LENGTH);
    input.getElement().setAttribute("aria-label", msg.code());
    input.getElement().setAttribute("placeholder", msg.code());
    input.getElement().setAttribute("autocomplete", "off");
    input.getElement().setAttribute("autocapitalize", "none");
    input.getElement().setAttribute("autocorrect", "off");
    input.getElement().setAttribute("spellcheck", "false");
    fields.add(input);
    Button generate = new Button(msg.generate());
    Button copy = new Button(msg.copyCode());
    generate.setStyleName("btn-validate smaller");
    copy.setStyleName("btn-validate smaller");
    generate.addClickHandler(event -> {
      input.setText(generateCode());
      error.setText("");
    });
    copy.addClickHandler(event -> {
      if (validateCode()) copyCode(input.getElement(), error.getElement(), msg.manualCopy());
    });
    fields.add(generate);
    fields.add(copy);
    error.getElement().setAttribute("role", "alert");
    fields.add(error);
  }

  private boolean validateCode() {
    boolean valid = TicketDTO.validCode(input.getText());
    error.setText(valid ? "" : msg.invalidCode(String.valueOf(TicketDTO.MAX_CODE_LENGTH)));
    if (!valid) input.setFocus(true);
    return valid;
  }

  public boolean applyTo(TicketDTO request) {
    if (!enabled.getValue()) {
      if (protectedTicket && !Window.confirm(msg.removeCode())) return false;
      request.setRemoveCode(protectedTicket);
    } else if (!protectedTicket || !input.getText().isEmpty()) {
      if (!validateCode()) return false;
      request.setSecurityCode(input.getText());
    }
    return true;
  }

  static void copied() {
    Snackbar.show(msg.codeCopied(), Snackbar.DELAY, Snackbar.INFO);
  }

  private static String generateCode() {
    ShareDefaults defaults = GWT.create(ShareDefaults.class);
    return generateCode(defaults.codeLength());
  }

  private static native String generateCode(int size) /*-{
    return $wnd.generateTicketCode(size);
  }-*/;

  private static native void copyCode(Element input, Element error, String manual) /*-{
    $wnd.copyTicketCode(input, error, manual, $entry(function () {
      @org.silverpeas.mobile.client.apps.sharesbox.SecurityCodeField::copied()();
    }));
  }-*/;
}
