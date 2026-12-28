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

package org.silverpeas.mobile.client.apps.contacts.pages.widgets;

import com.google.gwt.core.client.GWT;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.SpanElement;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.apps.contacts.events.app.ContactLoadEvent;
import org.silverpeas.mobile.client.apps.contacts.resources.ContactsMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.resources.ApplicationResources;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import org.silverpeas.mobile.shared.dto.PropertyDTO;
import java.util.LinkedHashMap;
import java.util.Map;

public class ContactItem extends Composite {
  interface Binder extends UiBinder<Widget, ContactItem> {}
  private static final Binder BINDER = GWT.create(Binder.class);
  private static final ContactsMessages MSG = GWT.create(ContactsMessages.class);
  private static final ApplicationResources ICONS = GWT.create(ApplicationResources.class);
  @UiField FlowPanel line, choices;

  public ContactItem() {
    initWidget(BINDER.createAndBindUi(this));
  }

  public static String text(String value) { return value == null ? "" : value.trim(); }

  public static String name(DetailUserDTO user) {
    String first = text(user.getFirstName());
    String last = text(user.getLastName());
    String name = Boolean.parseBoolean(ResourcesManager.getParam("directory.display.firstname.at.first"))
        ? first + " " + last : last + " " + first;
    return name.trim().isEmpty() ? text(user.geteMail()) : name.trim();
  }

  public static boolean matches(DetailUserDTO user, String query) {
    String pattern = query.toLowerCase();
    if (name(user).toLowerCase().contains(pattern) ||
        text(user.geteMail()).toLowerCase().contains(pattern)) return true;
    for (PropertyDTO p : user.getProperties()) {
      if (text(p.getValue()).toLowerCase().contains(pattern)) return true;
    }
    return false;
  }

  private static String initial(String value) {
    return text(value).isEmpty() ? "" : value.trim().substring(0, 1).toUpperCase();
  }

  public static FlowPanel portrait(DetailUserDTO user) {
    FlowPanel box = new FlowPanel();
    box.setStyleName("dir-portrait");
    String letters = initial(user.getFirstName()) + initial(user.getLastName());
    Label fallback = new Label(letters.isEmpty() ? initial(user.geteMail()) : letters);
    box.add(fallback);
    String src = text(user.getAvatar());
    if (!src.isEmpty() && !src.endsWith("/directory/jsp/icons/avatar.png")) {
      Image photo = new Image();
      photo.setAltText("");
      photo.addErrorHandler(e -> photo.setVisible(false));
      photo.setUrl(src);
      box.add(photo);
    }
    if (user.getConnected()) {
      box.addStyleName("dir-present");
      box.setTitle(MSG.online());
    }
    return box;
  }

  private static void number(Map<String, String> numbers, String value) {
    String digits = text(value).replaceAll("[ ().-]", "");
    if (digits.matches("\\+?[0-9]+")) numbers.put("tel:" + digits, value);
  }

  public static Map<String, String> numbers(DetailUserDTO user) {
    Map<String, String> result = new LinkedHashMap<>();
    number(result, user.getPhoneNumber());
    number(result, user.getCellularPhoneNumber());
    for (PropertyDTO p : user.getProperties()) {
      if (text(p.getHref()).startsWith("tel:") && !"fax".equalsIgnoreCase(p.getKey())) {
        result.put(p.getHref(), p.getValue());
      }
    }
    return result;
  }

  public static Widget call(Map<String, String> numbers, FlowPanel choices, boolean caption) {
    String icon = ICONS.call().getText();
    Widget control;
    if (numbers.size() == 1) {
      Anchor link = new Anchor();
      link.setHref(numbers.keySet().iterator().next());
      link.setHTML(icon);
      control = link;
    } else {
      Button expand = new Button(icon);
      expand.getElement().setAttribute("aria-expanded", "false");
      expand.addClickHandler(e -> {
        choices.setVisible(!choices.isVisible());
        expand.getElement().setAttribute("aria-expanded", String.valueOf(choices.isVisible()));
      });
      choices.add(new Label(MSG.chooseNumber()));
      for (String href : numbers.keySet()) choices.add(new Anchor(numbers.get(href), href));
      control = expand;
    }
    control.getElement().setAttribute("aria-label", MSG.callContactButton());
    if (caption) {
      SpanElement label = Document.get().createSpanElement();
      label.setInnerText(MSG.callContactButton());
      control.getElement().appendChild(label);
    }
    return control;
  }

  public void setData(DetailUserDTO user) {
    choices.setVisible(false);
    Button open = new Button();
    open.setStyleName("dir-open");
    open.addClickHandler(e -> EventBus.getInstance().fireEvent(
        new ContactLoadEvent(user.getId(), user.getContactInstance())));
    FlowPanel identity = new FlowPanel();
    identity.setStyleName("dir-identity");
    identity.add(new Label(name(user)));
    Map<String, String> phones = numbers(user);
    boolean details = false;
    for (PropertyDTO property : user.getProperties()) {
      if (text(property.getValue()).isEmpty()) continue;
      identity.add(new Label(property.getValue()));
      details = true;
    }
    if (!details && !text(user.geteMail()).isEmpty()) identity.add(new Label(user.geteMail()));
    line.add(portrait(user));
    line.add(open);
    line.add(identity);
    if (!phones.isEmpty()) {
      Widget action = call(phones, choices, false);
      action.setStyleName("dir-call");
      line.add(action);
    }
    open.getElement().setAttribute("aria-label", name(user));
  }
}
