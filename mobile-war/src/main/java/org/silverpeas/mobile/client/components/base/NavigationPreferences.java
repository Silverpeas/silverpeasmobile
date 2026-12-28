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
import com.google.gwt.storage.client.Storage;
import com.google.gwt.user.client.ui.Anchor;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.config.resources.ConfigMessages;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationAppInstanceChangedEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationShowContentEvent;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.animation.RippleAnimation;
import org.silverpeas.mobile.client.common.navigation.PageHistory;
import org.silverpeas.mobile.client.pages.search.SearchResultPage;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.client.resources.ApplicationResources;
import org.silverpeas.mobile.shared.dto.ContentDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;
import org.silverpeas.mobile.shared.dto.navigation.Apps;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.silverpeas.mobile.client.common.resources.ResourcesManager.getParam;

public final class NavigationPreferences {
  private static final NavigationDefaults DEFAULTS = GWT.create(NavigationDefaults.class);
  private static final int MIN_SLOTS = 3;
  private static final int MAX_SLOTS = 5;

  public static final class Item {
    public final String label, icon;
    private final String style, url;
    private final Runnable action;

    Item(String label, String icon, String style, Runnable action, String url) {
      this.label = label;
      this.icon = icon;
      this.style = style;
      this.action = action;
      this.url = url;
    }
  }

  final Map<String, Item> items = new LinkedHashMap<>();
  final List<String> footer = new ArrayList<>(), menu = new ArrayList<>();
  private final List<String> fixed = new ArrayList<>();
  private final String key;
  private final Runnable refresh;
  public final int max = limit("navigation.footer.max", DEFAULTS.maximum());
  public final int min = Math.min(max, limit("navigation.footer.min", DEFAULTS.minimum()));
  public final boolean enabled = Boolean.parseBoolean(getParam("navigation.customization.enabled", DEFAULTS.enabled()));
  public final int dragThreshold = positive("navigation.drag.threshold", DEFAULTS.dragThreshold());
  private String lastQuery = "";

  NavigationPreferences(DetailUserDTO user, Runnable refresh) {
    this.refresh = refresh;
    key = "spmobile.navigation.v1:" + GWT.getHostPageBaseURL() + ":" + user.getId();
    register(user);
    fixed.add("home");
    addKnown(fixed, getParam("navigation.footer.fixed", DEFAULTS.fixed()), max);
    defaults();
    if (enabled) {
      try {
        Storage store = Storage.getLocalStorageIfSupported();
        String value = store == null ? null : store.getItem(key);
        if (value != null && value.indexOf('|') > 0) {
          int split = value.indexOf('|');
          load(value.substring(0, split), value.substring(split + 1));
        }
      } catch (RuntimeException ignored) {
        defaults();
      }
    }
  }

  private static int limit(String property, int fallback) {
    return Math.max(MIN_SLOTS, Math.min(MAX_SLOTS, positive(property, fallback)));
  }

  private static int positive(String property, int fallback) {
    try {
      int value = Integer.parseInt(getParam(property).trim());
      return value > 0 ? value : fallback;
    } catch (NumberFormatException e) {
      return fallback;
    }
  }

  private void register(DetailUserDTO user) {
    ApplicationResources r = GWT.create(ApplicationResources.class);
    ApplicationMessages m = GWT.create(ApplicationMessages.class);
    ConfigMessages labels = GWT.create(ConfigMessages.class);
    items.put("home", new Item(m.home(), r.homeShortcut().getText(), "btn-list-navigation", NavigationMenu::goHome, null));
    items.put("favorites", new Item(labels.navFavorites(), r.favoritesShortcut().getText(), "btn-list-favoris",
        () -> open(ContentsTypes.Favortis, true), null));
    items.put("search", new Item(m.search(), r.search().getText(), "btn-search", this::search, null));
    items.put("directory", new Item(labels.navDirectory(), r.peoples().getText(), "btn-find-contact",
        () -> open(ContentsTypes.Contacts, true), null));
    items.put("tasks", new Item(labels.navTasks(), r.tasksShortcut().getText(), "btn-list-task",
        () -> open(ContentsTypes.Tasks, true), null));
    items.put("calendar", new Item(m.usercalendar(), r.usercalendar().getText(), "btn-calendar", this::calendar, null));
    if (user.isNotificationBox()) {
      items.put("notifications", new Item(m.notifications(), r.inbox().getText(), "btn-notifications",
          () -> open(ContentsTypes.NotificationsBox, false), null));
    }
    items.put("shares", new Item(m.shares(), r.sharebox().getText(), "btn-shares",
        () -> open(ContentsTypes.SharesBox, false), null));
    if (Boolean.parseBoolean(getParam("chat.enable"))) {
      items.put("chat", new Item(m.tchat().asString(), r.chatShortcut().getText(), "btn-update-tchat", null,
          getParam("navigation.chat.url", DEFAULTS.chatUrl())));
    }
    for (int i = 1; !getParam("customButtonUrl" + i).isEmpty(); i++) {
      items.put("custom" + i, new Item(getParam("customButtonLabel" + i, labels.navCustom(i)),
          r.sharebox().getText(), "btn-custom" + i, null, getParam("customButtonUrl" + i)));
    }
  }

  String menuId(String id) {
    switch (id) {
      case "calendar": return "usercalendar";
      case "notifications": return "notificationsbox";
      case "shares": return "sharesbox";
      default: return id;
    }
  }

  Anchor anchor(String id, boolean side) {
    Item item = items.get(id);
    Anchor a = new Anchor();
    a.setStylePrimaryName(side ? "ui-link" : item.style);
    if (side) a.setText(item.label);
    else a.setHTML(item.icon);
    a.getElement().setAttribute("aria-label", item.label);
    if (item.url != null) {
      a.setHref(item.url);
      if ("chat".equals(id)) a.setTarget("_blank");
    }
    a.addClickHandler(event -> {
      if (side) SpMobil.getMainPage().closeMenu();
      if (item.action != null) {
        event.preventDefault();
        item.action.run();
      }
      if (!side) RippleAnimation.play(event, 150);
    });
    return a;
  }

  private void open(ContentsTypes type, boolean root) {
    if (root) PageHistory.getInstance().goBackToFirst();
    ContentDTO content = new ContentDTO();
    content.setType(type.toString());
    if (type == ContentsTypes.Favortis) content.setInstanceId("");
    EventBus.getInstance().fireEvent(new NavigationShowContentEvent(content));
  }

  private void calendar() {
    ApplicationInstanceDTO app = new ApplicationInstanceDTO();
    app.setPersonnal(true);
    app.setId("userCalendar" + SpMobil.getUser().getId() + "_PCI");
    app.setType(Apps.userCalendar.name());
    EventBus.getInstance().fireEvent(new NavigationAppInstanceChangedEvent(app));
  }

  private void search() {
    PageHistory history = PageHistory.getInstance();
    PageContent current = history.size() == 0 ? null : history.getCurrent();
    if (current instanceof SearchResultPage) {
      ((SearchResultPage) current).focusQuery();
    } else if (current == null || current.canLeave()) {
      new SearchResultPage().open(lastQuery, value -> lastQuery = value);
    }
  }

  private void defaults() {
    load(getParam("navigation.footer.default", DEFAULTS.footer()),
        getParam("navigation.menu.default", DEFAULTS.menu()));
  }

  private void addKnown(List<String> list, String csv, int capacity) {
    for (String token : csv.split(",")) {
      String id = token.trim();
      if (items.containsKey(id) && !list.contains(id) && list.size() < capacity) list.add(id);
    }
  }

  private void load(String bar, String side) {
    footer.clear();
    footer.addAll(fixed);
    addKnown(footer, bar, max);
    menu.clear();
    addKnown(menu, side, items.size());
    addKnown(menu, bar, items.size());
    for (String id : items.keySet()) if (!menu.contains(id)) menu.add(id);
    menu.removeAll(footer);
    while (footer.size() < min && !menu.isEmpty()) footer.add(menu.remove(0));
  }

  public List<String> order(boolean bar) {
    return new ArrayList<>(bar ? footer : menu);
  }

  public Item item(String id) { return items.get(id); }
  public boolean locked(String id) { return fixed.contains(id); }

  public boolean move(String id, String target) {
    if (!enabled || locked(id) || !items.containsKey(id)) return false;
    List<String> list = footer.contains(id) ? footer : menu;
    if (target == null) {
      if (list == footer && footer.size() <= min || list == menu && footer.size() >= max) return false;
      list.remove(id);
      (list == footer ? menu : footer).add(id);
    } else {
      if (locked(target) || !items.containsKey(target) || id.equals(target)) return false;
      if (list.contains(target)) {
        int position = list.indexOf(target);
        list.remove(id);
        list.add(position, id);
      } else {
        List<String> other = list == footer ? menu : footer;
        other.set(other.indexOf(target), id);
        list.set(list.indexOf(id), target);
      }
    }
    return save(false);
  }

  public boolean reset() {
    defaults();
    return save(true);
  }

  private boolean save(boolean reset) {
    refresh.run();
    try {
      Storage store = Storage.getLocalStorageIfSupported();
      if (store == null) return false;
      if (reset) store.removeItem(key);
      else store.setItem(key, String.join(",", footer) + "|" + String.join(",", menu));
      return true;
    } catch (RuntimeException ignored) {
      return false;
    }
  }
}
