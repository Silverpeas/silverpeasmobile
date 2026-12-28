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
import com.google.gwt.core.client.Scheduler;
import elemental2.dom.Element;
import jsinterop.base.Js;
import com.google.gwt.event.shared.HandlerRegistration;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.Timer;
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.apps.contacts.events.app.ContactsLoadEvent;
import org.silverpeas.mobile.client.apps.contacts.events.pages.*;
import org.silverpeas.mobile.client.apps.contacts.pages.widgets.ContactItem;
import org.silverpeas.mobile.client.apps.contacts.resources.ContactsMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.UnorderedList;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.resources.ApplicationResources;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import org.silverpeas.mobile.shared.dto.contact.ContactFilters;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ContactsPage extends PageContent implements ContactsPagesEventHandler {
  interface Binder extends UiBinder<Widget, ContactsPage> {}
  private static final Binder BINDER = GWT.create(Binder.class);
  private final ContactsMessages msg = GWT.create(ContactsMessages.class);
  private final Map<String, Button> buttons = new LinkedHashMap<>();
  private final int pageSize = setting("directory.page.size", 15);
  private final int delay = setting("directory.search.delay", 300);
  private final Timer debounce = new Timer() {
    @Override public void run() { load(); }
  };
  @UiField FlowPanel tabs;
  @UiField TextBox filter;
  @UiField HTML searchIcon;
  @UiField Button clear, retry;
  @UiField Label summary, loading;
  @UiField UnorderedList list;
  private ContactsLoadEvent pending;
  private List<DetailUserDTO> limited;
  private String type, lastInitial;
  private int offset, scroll;
  private boolean more;
  private HandlerRegistration scrollHandler;

  private static int setting(String key, int fallback) {
    try {
      int value = Integer.parseInt(ResourcesManager.getParam(key));
      return value > 0 ? value : fallback;
    } catch (NumberFormatException ignored) {
      return fallback;
    }
  }

  public ContactsPage() {
    initWidget(BINDER.createAndBindUi(this));
    setPageTitle(msg.title());
    list.getElement().setId("list-contacts");
    ApplicationResources icons = GWT.create(ApplicationResources.class);
    searchIcon.setHTML(icons.search().getText());
    filter.getElement().setAttribute("placeholder", msg.search());
    filter.getElement().setAttribute("aria-label", msg.search());
    filter.getElement().setAttribute("enterkeyhint", "search");
    clear.setHTML(icons.directoryClear().getText());
    clear.getElement().setAttribute("aria-label", msg.clearSearch());
    clear.addClickHandler(e -> {
      filter.setText("");
      reset(false);
      filter.setFocus(true);
    });
    Element input = Js.uncheckedCast(filter.getElement());
    input.addEventListener("input", e -> reset(true));
    loading.setText(msg.loading());
    summary.getElement().setAttribute("aria-live", "polite");
    retry.setText(msg.retry());
    retry.addClickHandler(e -> load());
    EventBus.getInstance().addHandler(AbstractContactsPagesEvent.TYPE, this);
  }

  public void init(ContactFilters available) {
    List<String> enabled = Arrays.asList(ResourcesManager.getParam("directory.display.tabs").split(","));
    if (enabled.contains("allcontacts")) tab("allcontacts", ContactFilters.ALL, msg.allContacts());
    if (enabled.contains("mycontacts") && available.isHasPersonnalContacts()) {
      tab("mycontacts", ContactFilters.MY, msg.myContacts());
    }
    if (enabled.contains("allextcontacts") && available.isHasContacts()) {
      tab("allextcontacts", ContactFilters.ALL_EXT, msg.allExtContacts());
    }
    if (type == null && !buttons.isEmpty()) type = buttons.keySet().iterator().next();
    tabs.setVisible(buttons.size() > 1);
    reset(false);
  }

  private void tab(String key, String value, String title) {
    Button button = new Button();
    button.setText(title);
    button.addClickHandler(e -> {
      if (!value.equals(type)) {
        type = value;
        reset(false);
      }
    });
    tabs.add(button);
    buttons.put(value, button);
    if (key.equals(ResourcesManager.getParam("directory.display.tab.default"))) type = value;
  }

  public void setRestrictedContacts(List<DetailUserDTO> contacts) {
    tabs.setVisible(false);
    limited = contacts;
    reset(false);
  }

  private void reset(boolean delayed) {
    debounce.cancel();
    pending = null;
    more = false;
    offset = scroll = 0;
    lastInitial = null;
    list.clear();
    summary.setVisible(false);
    retry.setVisible(false);
    clear.setVisible(!filter.getText().isEmpty());
    loading.setVisible(true);
    for (String key : buttons.keySet()) {
      buttons.get(key).getElement().setAttribute("aria-pressed", String.valueOf(key.equals(type)));
    }
    if (isVisible()) Window.scrollTo(0, 0);
    if (delayed) debounce.schedule(delay);
    else load();
  }

  private void load() {
    if (pending != null) return;
    retry.setVisible(false);
    loading.setVisible(true);
    String query = filter.getText().trim();
    if (limited != null || type == null) {
      List<DetailUserDTO> matches = new ArrayList<>();
      if (limited != null) {
        for (DetailUserDTO user : limited) {
          if (ContactItem.matches(user, query)) matches.add(user);
        }
      }
      append(matches, matches.size());
      return;
    }
    pending = new ContactsLoadEvent(type, query, pageSize, offset);
    EventBus.getInstance().fireEvent(pending);
  }

  @Override public void onContactsLoaded(ContactsLoadedEvent event) {
    if (pending != event.getRequest()) return;
    pending = null;
    if (event.getListUserDetailDTO() == null) {
      loading.setVisible(false);
      more = false;
      retry.setVisible(true);
      return;
    }
    append(event.getListUserDetailDTO(), event.getTotal());
  }

  private void append(List<DetailUserDTO> users, int total) {
    boolean searching = !filter.getText().trim().isEmpty();
    for (DetailUserDTO user : users) {
      String initial = user.getDirectoryInitial();
      if (!searching && initial != null && !initial.equals(lastInitial)) {
        list.add(new Label(initial), "dir-letter");
        lastInitial = initial;
      }
      ContactItem item = new ContactItem();
      item.setData(user);
      list.add(item);
    }
    offset += users.size();
    more = limited == null && !users.isEmpty() && (total < 0 ? users.size() == pageSize : offset < total);
    loading.setVisible(false);
    summary.setVisible(offset == 0 || (searching && total >= 0));
    summary.setText(offset == 0 ? msg.empty() : total == 1 ? msg.oneResult() : msg.results(total));
    Scheduler.get().scheduleDeferred(this::checkEnd);
  }

  private void checkEnd() {
    // During page transitions the temporary container is attached but still hidden.
    if (more && pending == null && isAttached() && isVisible() && list.getOffsetHeight() > 0 &&
        list.getAbsoluteTop() + list.getOffsetHeight() <= Window.getScrollTop() + Window.getClientHeight()) {
      load();
    }
  }

  @Override protected void onLoad() {
    super.onLoad();
    scrollHandler = Window.addWindowScrollHandler(e -> checkEnd());
    Scheduler.get().scheduleDeferred(() -> {
      if (isAttached() && isVisible()) {
        Window.scrollTo(0, scroll);
        checkEnd();
      }
    });
  }

  @Override protected void onUnload() {
    if (scrollHandler != null) scrollHandler.removeHandler();
    super.onUnload();
  }

  @Override public void hide() {
    scroll = Window.getScrollTop();
    super.hide();
  }

  @Override public void stop() {
    debounce.cancel();
    pending = null;
    EventBus.getInstance().removeHandler(AbstractContactsPagesEvent.TYPE, this);
    super.stop();
  }

  @Override public void onStopPage(ContactsStopPagesdEvent event) { stop(); }
}
