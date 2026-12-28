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

package org.silverpeas.mobile.client.apps.contacts.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.safehtml.shared.SafeHtmlUtils;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.contacts.pages.widgets.ContactItem;
import org.silverpeas.mobile.client.apps.contacts.pages.widgets.FieldItem;
import org.silverpeas.mobile.client.apps.contacts.resources.ContactsMessages;
import org.silverpeas.mobile.client.apps.notifications.pages.NotificationSenderPage;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.UnorderedList;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.resources.ApplicationResources;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import org.silverpeas.mobile.shared.dto.PropertyDTO;
import java.util.*;

import static org.silverpeas.mobile.client.apps.contacts.pages.widgets.ContactItem.text;

public class ContactPage extends PageContent {
  interface Binder extends UiBinder<Widget, ContactPage> {}
  private static final Binder BINDER = GWT.create(Binder.class);
  private final ContactsMessages msg = GWT.create(ContactsMessages.class);
  private final ApplicationResources icons = GWT.create(ApplicationResources.class);
  private static final String MAIL = svg("M2 4h20v16H2z M3 6l9 7 9-7v2l-9 7-9-7z");
  private static final String BELL = svg("M10 3a2 2 0 0 1 4 0c4 1 5 4 5 8v4l2 2v1H3v-1l2-2v-4c0-4 1-7 5-8M9 20h6a3 3 0 0 1-6 0");
  private static final String COPY = svg("M3 2h13v2H5v13H3z M7 6h14v16H7z M9 8v12h10V8z");
  @UiField FlowPanel identity, actions, choices;
  @UiField UnorderedList fields;

  private static String svg(String path) {
    return "<svg viewBox='0 0 24 24' aria-hidden='true'><path fill-rule='evenodd' d='" + path + "'/></svg>";
  }

  public ContactPage() {
    initWidget(BINDER.createAndBindUi(this));
  }

  public void setData(DetailUserDTO user) {
    boolean external = !text(user.getContactInstance()).isEmpty();
    setPageTitle(external ? msg.external() : msg.profile());
    fields.clear();
    identity.clear();
    actions.clear();
    choices.clear();
    choices.setVisible(false);
    identity.add(ContactItem.portrait(user));
    Label name = new Label(ContactItem.name(user));
    name.setStyleName("dir-name");
    identity.add(name);
    String selection = ResourcesManager.getParam(external ? "directory.contact.properties"
        : "directory.user.properties");
    String subtitle = text(user.getStatus());
    for (String key : selection.split(",")) {
      if (!subtitle.isEmpty()) break;
      for (PropertyDTO prop : user.getProperties()) {
        if (key.trim().equals(prop.getKey()) && text(prop.getHref()).isEmpty() &&
            prop.getFormattedHtml() == null && !text(prop.getValue()).isEmpty()) {
          subtitle = prop.getValue();
          break;
        }
      }
    }
    if (!subtitle.isEmpty()) identity.add(new Label(subtitle));
    if (!external && user.getConnected()) {
      Label online = new Label(msg.online());
      online.setStyleName("dir-online");
      identity.add(online);
    }
    Map<String, String> phones = ContactItem.numbers(user);
    String mobile = text(user.getCellularPhoneNumber());
    String email = text(user.geteMail());
    List<PropertyDTO> coordinates = new ArrayList<>();
    List<PropertyDTO> details = new ArrayList<>();
    boolean xml = false;
    for (PropertyDTO p : user.getProperties()) {
      if (text(p.getValue()).isEmpty()) continue;
      if (!text(p.getSection()).isEmpty()) xml = true;
      String href = text(p.getHref());
      if (href.startsWith("tel:") && "cellularPhone".equalsIgnoreCase(p.getKey())) mobile = p.getValue();
      if (email.isEmpty() && href.startsWith("mailto:")) email = p.getValue();
      if (!xml && (href.startsWith("tel:") || href.startsWith("mailto:"))) coordinates.add(p);
      else details.add(p);
    }
    if (!phones.isEmpty()) actions.add(ContactItem.call(phones, choices, true));
    if (!email.isEmpty()) link(MAIL, msg.emailAction(), "mailto:" + email);
    if (!mobile.isEmpty()) link(icons.sms().getText(), msg.sms(), "sms:" + mobile.replaceAll("[ ().-]", ""));
    if (!external && !user.getId().equals(SpMobil.getUser().getId())) {
      Button notify = new Button(caption(BELL, msg.notifyUser()));
      notify.addClickHandler(e -> NotificationSenderPage.openForContact(user, msg.sendNotification()));
      actions.add(notify);
    }
    actions.setVisible(actions.getWidgetCount() > 0);
    if (!coordinates.isEmpty() || !text(user.geteMail()).isEmpty() ||
        !text(user.getPhoneNumber()).isEmpty() || !text(user.getFaxPhoneNumber()).isEmpty() ||
        !text(user.getCellularPhoneNumber()).isEmpty()) {
      section(msg.coordinates());
      coordinate(msg.phone(), user.getPhoneNumber(), "tel:");
      coordinate(msg.mobile(), user.getCellularPhoneNumber(), "tel:");
      coordinate(msg.fax(), user.getFaxPhoneNumber(), "");
      for (PropertyDTO p : coordinates) field(p);
      coordinate(msg.emailAction(), user.geteMail(), "mailto:");
    }
    boolean first = true;
    for (PropertyDTO p : details) {
      if (!text(p.getSection()).isEmpty()) section(p.getSection());
      else if (first) section(msg.additional());
      field(p);
      first = false;
    }
  }

  private void section(String title) {
    fields.add(new Label(title), "directory-section");
  }

  private String caption(String icon, String caption) {
    return icon + "<span>" + SafeHtmlUtils.htmlEscape(caption) + "</span>";
  }

  private void link(String icon, String label, String href) {
    Anchor action = new Anchor();
    action.setHTML(caption(icon, label));
    action.setHref(href);
    actions.add(action);
  }

  private void coordinate(String label, String value, String scheme) {
    if (text(value).isEmpty()) return;
    PropertyDTO property = new PropertyDTO();
    property.setLabel(label);
    property.setValue(value);
    if (!scheme.isEmpty()) property.setHref(scheme + value);
    field(property);
  }

  private void field(PropertyDTO property) {
    FieldItem item = new FieldItem();
    String label = text(property.getLabel()).isEmpty() ? property.getKey() : property.getLabel();
    item.setData(label, property);
    if (!text(property.getHref()).isEmpty()) {
      Button copy = new Button(COPY);
      copy.getElement().setAttribute("aria-label", msg.copy() + " " + label);
      copy.addClickHandler(e -> copyValue(property.getValue()));
      item.setContent(copy);
    }
    fields.add(item);
  }

  private native void copyValue(String text) /*-{
    var self = this;
    var done = $entry(function(ok) {
      self.@org.silverpeas.mobile.client.apps.contacts.pages.ContactPage::copied(Z)(ok);
    });
    if (!$wnd.navigator.clipboard) { done(false); return; }
    $wnd.navigator.clipboard.writeText(text).then(function(){ done(true); }, function(){ done(false); });
  }-*/;

  private void copied(boolean ok) {
    Snackbar.show(ok ? msg.copied() : msg.copyFailed(), Snackbar.DELAY, ok ? Snackbar.INFO : Snackbar.WARNING);
  }
}
