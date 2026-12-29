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

package org.silverpeas.mobile.client.apps.favorites.pages;

import org.silverpeas.mobile.client.components.SearchField;
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import com.google.gwt.core.client.GWT;
import com.google.gwt.core.client.Scheduler;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.event.dom.client.*;
import com.google.gwt.storage.client.Storage;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.Timer;
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.favorites.events.app.FavoritesDeleteEvent;
import org.silverpeas.mobile.client.apps.favorites.events.app.FavoritesLoadEvent;
import org.silverpeas.mobile.client.apps.favorites.events.pages.*;
import org.silverpeas.mobile.client.apps.favorites.resources.FavoritesMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.navigation.LinksManager;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.components.UnorderedList;
import org.silverpeas.mobile.client.components.base.*;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.client.resources.ApplicationResources;
import org.silverpeas.mobile.shared.dto.MyLinkCategoryDTO;
import org.silverpeas.mobile.shared.dto.MyLinkDTO;
import org.silverpeas.mobile.shared.dto.hyperlink.HyperLinkDTO;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class FavoritesPage extends PageContent implements FavoritesPagesEventHandler {
  interface Binder extends UiBinder<Widget, FavoritesPage> {}
  private static final Binder BINDER = GWT.create(Binder.class);
  private final ApplicationMessages app = GWT.create(ApplicationMessages.class);
  private final FavoritesMessages msg = GWT.create(FavoritesMessages.class);
  private final ApplicationResources icons = GWT.create(ApplicationResources.class);
  @UiField UnorderedList favorites;
  @UiField FlowPanel tools;
  private final TextBox search = new TextBox();
  private final Button toggleAll = new Button();
  private final Set<Integer> visibleGroups = new HashSet<>();
  private final String foldedKey = "favorites.folded." + SpMobil.getUser().getId();
  private final Label status = new Label();
  private final Set<Integer> selected = new HashSet<>();
  private final Set<Integer> folded = new HashSet<>();
  private final Set<Integer> searchFolded = new HashSet<>();
  private final List<MyLinkCategoryDTO> categories = new ArrayList<>();
  private List<MyLinkDTO> links = new ArrayList<>();
  private final Map<Integer, List<MyLinkDTO>> groups = new HashMap<>();
  private int scroll;
  private boolean ready;

  public FavoritesPage() {
    initWidget(BINDER.createAndBindUi(this));
    setPageTitle(app.favorites().asString());
    search.getElement().setAttribute("type", "search");
    search.getElement().setAttribute("placeholder", msg.search());
    search.getElement().setAttribute("aria-label", msg.search());
    elemental2.dom.Element input = jsinterop.base.Js.uncheckedCast(search.getElement());
    input.addEventListener("input", e -> {
      searchFolded.clear();
      render();
    });
    tools.add(SearchField.wrap(search));
    restoreFolded();
    toggleAll.setStyleName("fav-toggle-all");
    toggleAll.addClickHandler(e -> {
      if (collapsed().containsAll(visibleGroups)) collapsed().removeAll(visibleGroups);
      else collapsed().addAll(visibleGroups);
      foldingChanged();
    });
    tools.add(toggleAll);
    status.getElement().setAttribute("role", "status");
    tools.add(status);
    EventBus.getInstance().addHandler(AbstractFavoritesPagesEvent.TYPE, this);
    EventBus.getInstance().fireEvent(new FavoritesLoadEvent());
  }

  @Override public void onFavoritesLoaded(FavoritesLoadedEvent event) {
    ready = true;
    selected.clear();
    setSelectionMode(false);
    categories.clear();
    MyLinkCategoryDTO other = new MyLinkCategoryDTO();
    other.setName(app.favoritesWithoutCategory());
    categories.add(other);
    categories.addAll(event.getCategories());
    groups.clear();
    for (MyLinkCategoryDTO category : categories) groups.put(id(category.getCatId()), new ArrayList<>());
    folded.retainAll(groups.keySet());
    links = event.getFavorites();
    for (MyLinkDTO link : links) {
      List<MyLinkDTO> group = groups.get(id(link.getCategoryId()));
      if (group == null) group = groups.get(-1);
      group.add(link);
    }
    render();
    if (isVisible()) updateHeader();
  }

  private static int id(Number number) { return number == null ? -1 : number.intValue(); }
  static String text(String value) { return value == null ? "" : value; }

  private Set<Integer> collapsed() {
    return search.getText().trim().isEmpty() ? folded : searchFolded;
  }

  private void restoreFolded() {
    try {
      Storage storage = Storage.getLocalStorageIfSupported();
      String saved = storage == null ? null : storage.getItem(foldedKey);
      if (saved == null || saved.isEmpty()) return;
      for (String key : saved.split(",")) {
        try {
          folded.add(Integer.valueOf(key));
        } catch (NumberFormatException ignored) {
          // Ignore invalid category identifiers.
        }
      }
    } catch (RuntimeException ignored) {
      // Storage can be disabled by the browser.
    }
  }

  private void foldingChanged() {
    if (collapsed() == folded) {
      try {
        Storage storage = Storage.getLocalStorageIfSupported();
        if (storage != null) {
          StringBuilder saved = new StringBuilder();
          for (Integer key : folded) {
            if (saved.length() > 0) saved.append(',');
            saved.append(key);
          }
          storage.setItem(foldedKey, saved.toString());
        }
      } catch (RuntimeException ignored) {
        // Keep the in-memory state when storage is unavailable.
      }
    }
    render();
  }

  private void updateToggle() {
    toggleAll.setVisible(!isSelectionMode() && visibleGroups.size() > 1);
    boolean expand = collapsed().containsAll(visibleGroups);
    toggleAll.setText(expand ? msg.expand() : msg.collapse());
    toggleAll.setStyleDependentName("expand", expand);
  }

  private void render() {
    if (!ready) return;
    favorites.clear();
    visibleGroups.clear();
    String query = search.getText().trim().toLowerCase();
    int total = 0;
    for (MyLinkCategoryDTO category : categories) {
      int key = id(category.getCatId());
      List<MyLinkDTO> matches = new ArrayList<>();
      for (MyLinkDTO link : groups.get(key)) {
        if (text(link.getName()).toLowerCase().contains(query) ||
            text(link.getDescription()).toLowerCase().contains(query)) {
          matches.add(link);
        }
      }
      if (matches.isEmpty()) continue;
      visibleGroups.add(key);
      total += matches.size();
      boolean open = !collapsed().contains(key);
      Button bar = new Button();
      bar.setStyleName("fav-section");
      Command updateCount = () -> {
        int checked = 0;
        for (MyLinkDTO match : matches) if (selected.contains(id(match.getLinkId()))) checked++;
        bar.setText(category.getName() + " (" + (checked > 0 ? checked + "/" : "") + matches.size() + ")");
      };
      updateCount.execute();
      bar.getElement().setAttribute("aria-expanded", String.valueOf(open));
      bar.addClickHandler(e -> {
        if (open) collapsed().add(key);
        else collapsed().remove(key);
        foldingChanged();
      });
      favorites.add(bar);
      if (open) for (MyLinkDTO link : matches) favorites.add(new Row(link, updateCount));
    }
    updateToggle();
    status.setText(links.isEmpty() ? msg.empty() : query.isEmpty() ? "" :
        total == 0 ? msg.none() : total == 1 ? msg.oneResult() : msg.results(total));
    status.setVisible(!status.getText().isEmpty());
  }

  private class Row extends Button {
    private final MyLinkDTO link;
    private boolean held;
    private final Timer press = new Timer() {
      @Override public void run() {
        if (!isAttached() || !FavoritesPage.this.isVisible()) return;
        held = true;
        toggle();
      }
    };

    private final Command updateCount;

    Row(MyLinkDTO data, Command updateCount) {
      this.updateCount = updateCount;
      link = data;
      setStyleName("fav-row");
      String url = text(link.getUrl());
      Element icon = Document.get().createSpanElement();
      icon.setClassName("fav-icon");
      icon.setAttribute("aria-hidden", "true");
      icon.setInnerHTML(iconFor(url));
      if (url.contains("/Component/")) icon.addClassName("fav-app");
      getElement().appendChild(icon);
      Element label = Document.get().createSpanElement();
      label.setInnerText(link.getName());
      String description = text(link.getDescription());
      if (description.isEmpty() || description.equals(link.getName())) description = subtitle(url);
      if (!description.isEmpty()) {
        Element detail = Document.get().createElement("small");
        detail.setInnerText(description);
        label.appendChild(detail);
      }
      getElement().appendChild(label);
      mark();
      addDomHandler(e -> e.preventDefault(), ContextMenuEvent.getType());
      addTouchStartHandler(e -> {
        held = false;
        press.cancel();
        if (e.getTouches().length() == 1 && !isSelectionMode()) press.schedule(holdDelay());
      });
      addTouchMoveHandler(e -> press.cancel());
      addTouchCancelHandler(e -> press.cancel());
      addTouchEndHandler(e -> {
        press.cancel();
        if (held) e.preventDefault();
      });
      addMouseDownHandler(e -> held = false);
      addClickHandler(e -> {
        if (held) { held = false; return; }
        if (isSelectionMode()) toggle();
        else open(link);
      });
    }

    @Override protected void onUnload() { press.cancel(); super.onUnload(); }

    private void mark() {
      boolean active = selected.contains(id(link.getLinkId()));
      setStyleName("fav-selected", active);
      getElement().setAttribute("aria-pressed", String.valueOf(active));
    }

    private void toggle() {
      int key = id(link.getLinkId());
      if (!selected.remove(key)) selected.add(key);
      setSelectionMode(!selected.isEmpty());
      // Keep the touch target attached until touchend to suppress the synthetic click.
      mark();
      updateCount.execute();
      updateHeader();
    }
  }

  private int holdDelay() {
    try {
      int delay = Integer.parseInt(ResourcesManager.getParam("favorites.selection.delay"));
      if (delay > 0) return delay;
    } catch (NumberFormatException ignored) {
      // Existing installations use the standard long press duration.
    }
    return 400;
  }

  private String iconFor(String url) {
    if (url.contains("/Space/")) return "";
    if (url.contains("/Topic/")) return icons.folder().getText();
    if (url.contains("/Publication/") || url.contains("/File/")) return icons.publication().getText();
    if (url.contains("/Component/")) {
      String type = url.substring(url.lastIndexOf('/') + 1).replaceAll("[0-9]+$", "");
      switch (type) {
        case "kmelia": return icons.ged().getText();
        case "quickinfo": return icons.news().getText();
        case "almanach": return icons.calendar().getText();
        case "yellowpages": return icons.peoples().getText();
        case "blog": return icons.blog().getText();
        case "gallery": return icons.mediaLib().getText();
        case "webPages": return icons.webpage().getText();
        case "formsOnline": return icons.form().getText();
        case "survey": return icons.quizz().getText();
        case "classifieds": return icons.classifieds().getText();
        case "resourcesManager": return icons.bookonline().getText();
        case "questionReply": return icons.faq().getText();
        case "pollingStation": return icons.poll().getText();
        case "orgchartGroup": return icons.orgchartGroup().getText();
        default: return icons.link().getText();
      }
    }
    if (url.contains("/Event/")) return icons.calendar().getText();
    if (url.contains("/Media/") || url.contains("/Rgallery/")) return icons.mediaLib().getText();
    return icons.link().getText();
  }

  private String subtitle(String url) {
    if (url.contains("/Space/")) return msg.space();
    if (url.contains("/Component/")) return msg.application();
    if (url.contains("/Topic/")) return msg.folder();
    if (url.contains("/Publication/")) return msg.publication();
    if (url.contains("/Event/")) return msg.event();
    if (url.startsWith("/")) return "";
    Anchor anchor = new Anchor();
    anchor.setHref(url);
    return anchor.getElement().getPropertyString("hostname");
  }

  private void open(MyLinkDTO link) {
    String url = text(link.getUrl());
    if (url.startsWith("/") && !url.startsWith("//")) {
      if (url.contains("/Topic/") && !url.contains("?")) {
        Snackbar.show(msg.invalid(), Snackbar.DELAY, Snackbar.WARNING);
        return;
      }
      HyperLinkDTO target = new HyperLinkDTO();
      target.setUrl(url);
      LinksManager.processLink(target);
    } else if (FavoriteEditor.validAddress(url)) {
      Window.open(url, "_blank", "noopener,noreferrer");
    } else {
      Snackbar.show(msg.invalid(), Snackbar.DELAY, Snackbar.WARNING);
    }
  }

  private static class MenuEntry extends ActionItem {
    MenuEntry(String id, String label, Command command) {
      setId("favorite-" + id);
      Anchor anchor = new Anchor();
      anchor.setText(label);
      anchor.setHref("#");
      anchor.addClickHandler(e -> {
        e.preventDefault();
        ActionsMenu.close(getElement());
        command.execute();
      });
      HTMLPanel item = new HTMLPanel("li", "");
      item.add(anchor);
      initWidget(item);
    }
  }

  private void updateHeader() {
    resetPageActions();
    PageHeader header = SpMobil.getMainPage().getHeader();
    header.closeMenuQVF();
    header.setSelectionLabel(isSelectionMode() ? msg.cancel() : null);
    search.setEnabled(!isSelectionMode());
    updateToggle();
    int count = selected.size();
    if (!isSelectionMode()) {
      if (!links.isEmpty()) addActionMenu(new MenuEntry("select", msg.select(), () -> {
        setSelectionMode(true);
        updateHeader();
      }));
      addActionMenu(new MenuEntry("external", msg.external(), () -> FavoriteEditor.external(categories)));
      addActionMenu(new MenuEntry("create", msg.create(), () -> FavoriteEditor.category(categories, false)));
      if (categories.size() > 1) {
        addActionMenu(new MenuEntry("manage", msg.manage(), () -> FavoriteEditor.category(categories, true)));
      }
      setPageTitle(app.favorites().asString());
      return;
    }
    List<MyLinkDTO> selection = new ArrayList<>();
    for (MyLinkDTO link : links) if (selected.contains(id(link.getLinkId()))) selection.add(link);
    if (count == 1) addActionMenu(new MenuEntry("edit", msg.edit(),
        () -> edit(selection, false)));
    if (count > 0) addActionMenu(new MenuEntry("move", msg.move(), () -> edit(selection, true)));
    if (count == 1) addActionMenu(new MenuEntry("copy", msg.copy(), () -> copy(selection.get(0))));
    if (count > 0) addActionMenu(new MenuEntry("delete", msg.remove(), () ->
        Snackbar.showStackedConfirmation(count == 1 ? msg.deleteOne() : msg.deleteConfirmation(count),
            msg.remove(), app.cancelBtnLabel(), () -> {
          if (!isVisible() || !isSelectionMode() || selected.size() != count) return;
          for (MyLinkDTO link : selection) if (!selected.contains(id(link.getLinkId()))) return;
          FavoritesDeleteEvent event = new FavoritesDeleteEvent();
          event.setSelection(selection);
          exitSelection();
          EventBus.getInstance().fireEvent(event);
        }, null)).asDestructive());
    setPageTitle(count == 1 ? msg.oneSelected() : msg.selected(count));
  }

  private void edit(List<MyLinkDTO> selection, boolean move) {
    exitSelection();
    FavoriteEditor.edit(categories, selection, move);
  }

  private void exitSelection() {
    selected.clear();
    setSelectionMode(false);
    render();
    updateHeader();
  }

  private void copy(MyLinkDTO link) {
    copyValue(ApplicationContext.absoluteLink(text(link.getUrl())));
    exitSelection();
  }

  private native void copyValue(String text) /*-{
    var self = this;
    var done = $entry(function(ok) {
      self.@org.silverpeas.mobile.client.apps.favorites.pages.FavoritesPage::copied(Z)(ok);
    });
    if (!$wnd.navigator.clipboard) { done(false); return; }
    $wnd.navigator.clipboard.writeText(text).then(function(){ done(true); }, function(){ done(false); });
  }-*/;

  private void copied(boolean ok) {
    Snackbar.show(ok ? msg.copied() : msg.failed(), Snackbar.DELAY, ok ? Snackbar.INFO : Snackbar.WARNING);
  }

  @Override public boolean canLeave() {
    if (!isSelectionMode()) return true;
    exitSelection();
    return false;
  }

  @Override public void hide() {
    scroll = Window.getScrollTop();
    if (isSelectionMode()) SpMobil.getMainPage().getHeader().setSelectionLabel(null);
    super.hide();
  }

  @Override public void setVisible(boolean visible) {
    super.setVisible(visible);
    if (visible && ready) updateHeader();
  }

  @Override protected void onLoad() {
    super.onLoad();
    if (ready) {
      Scheduler.get().scheduleDeferred(() -> {
        if (isAttached() && isVisible()) Window.scrollTo(0, scroll);
      });
    }
  }

  @Override public void stop() {
    if (isSelectionMode()) SpMobil.getMainPage().getHeader().setSelectionLabel(null);
    EventBus.getInstance().removeHandler(AbstractFavoritesPagesEvent.TYPE, this);
    super.stop();
  }
}
