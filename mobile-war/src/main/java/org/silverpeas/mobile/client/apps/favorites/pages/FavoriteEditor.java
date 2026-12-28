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

import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.apps.favorites.events.app.FavoritesLoadEvent;
import org.silverpeas.mobile.client.apps.favorites.resources.FavoritesMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.shared.dto.MyLinkCategoryDTO;
import org.silverpeas.mobile.shared.dto.MyLinkDTO;
import org.silverpeas.mobile.shared.services.rest.ServiceMyLinks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class FavoriteEditor extends PageContent {
  private enum Mode { ADD, EXTERNAL, EDIT, MOVE, CREATE, MANAGE }
  private final FavoritesMessages msg = GWT.create(FavoritesMessages.class);
  private final ApplicationMessages app = GWT.create(ApplicationMessages.class);
  private final ServiceMyLinks service = ServicesLocator.getServiceMyLinks();
  private final FlowPanel form = new FlowPanel();
  private final TextBox name = new TextBox();
  private final TextArea description = new TextArea();
  private final TextBox address = new TextBox();
  private final ListBox choices = new ListBox();
  private final Button submit = new Button();
  private final Button remove = new Button();
  private final Mode mode;
  private final List<MyLinkCategoryDTO> categories;
  private final List<MyLinkDTO> links;
  private boolean busy;

  public static void add(MyLinkDTO link) {
    FavoriteEditor editor = new FavoriteEditor(Mode.ADD, new ArrayList<>(), Collections.singletonList(link));
    editor.show();
    editor.loadCategories();
  }

  static void external(List<MyLinkCategoryDTO> categories) {
    new FavoriteEditor(Mode.EXTERNAL, categories, Collections.singletonList(new MyLinkDTO())).show();
  }

  static void edit(List<MyLinkCategoryDTO> categories, List<MyLinkDTO> links, boolean move) {
    new FavoriteEditor(move ? Mode.MOVE : Mode.EDIT, categories, links).show();
  }

  static void category(List<MyLinkCategoryDTO> categories, boolean manage) {
    new FavoriteEditor(manage ? Mode.MANAGE : Mode.CREATE, categories, Collections.emptyList()).show();
  }

  private FavoriteEditor(Mode mode, List<MyLinkCategoryDTO> categories, List<MyLinkDTO> links) {
    this.mode = mode;
    this.categories = new ArrayList<>(categories);
    this.links = links;
    initWidget(form);
    form.setStyleName("ui-content ui-body-a fav-editor");
    switch (mode) {
      case ADD: setPageTitle(msg.addToFavoritesContent()); break;
      case EDIT: setPageTitle(msg.editTitle()); break;
      case MOVE: setPageTitle(msg.move()); break;
      case EXTERNAL: setPageTitle(msg.external()); break;
      case CREATE: setPageTitle(msg.create()); break;
      case MANAGE: setPageTitle(msg.manage()); break;
    }
    if (mode == Mode.MANAGE) {
      field(msg.category(), choices);
      for (int i = 1; i < categories.size(); i++) choices.addItem(categories.get(i).getName());
      choices.addChangeHandler(e -> showCategory());
      showCategory();
    }
    if (mode != Mode.MOVE) {
      field(msg.name(), name);
      if (mode == Mode.EXTERNAL) {
        field(msg.address(), address);
        address.getElement().setAttribute("type", "url");
      }
      field(msg.description(), description);
      if (!links.isEmpty()) {
        MyLinkDTO link = links.get(0);
        name.setText(link.getName());
        description.setText(FavoritesPage.text(link.getDescription()));
      }
    }
    if (!links.isEmpty()) {
      field(msg.category(), choices);
      if (mode != Mode.ADD) populate();
    }
    submit.setText(mode == Mode.ADD || mode == Mode.EXTERNAL ? msg.add() : msg.save());
    submit.setEnabled(mode != Mode.ADD);
    submit.addClickHandler(e -> save());
    form.add(submit);
    if (mode == Mode.MANAGE) {
      remove.setText(msg.removeCategory());
      remove.setStyleName("fav-remove");
      remove.addClickHandler(e -> {
        int id = currentCategory().getCatId().intValue();
        Snackbar.showStackedConfirmation(msg.confirmCategory(), msg.remove(), app.cancelBtnLabel(), () -> {
          if (isAttached() && !busy && id == currentCategory().getCatId().intValue()) {
            new Write<Void>() {
              @Override void send() { service.deleteCategory(id, this); }
            }.attempt();
          }
        }, null);
      });
      form.add(remove);
    }
  }

  private void field(String label, Widget input) {
    form.add(new Label(label));
    input.getElement().setAttribute("aria-label", label);
    form.add(input);
  }

  private void loadCategories() {
    new RestMethodCallbackOnlineOnly<List<MyLinkCategoryDTO>>() {
      @Override public void attempt() {
        super.attempt();
        service.getMyCategories(this);
      }
      @Override public void onSuccess(RestMethod method, List<MyLinkCategoryDTO> result) {
        super.onSuccess(method, result);
        categories.add(new MyLinkCategoryDTO());
        categories.addAll(result);
        populate();
        submit.setEnabled(true);
      }
    }.attempt();
  }

  private void populate() {
    if (mode == Mode.MOVE) choices.addItem(msg.choose(), "");
    choices.addItem(app.favoritesWithoutCategory(), "-1");
    Double current = links.get(0).getCategoryId();
    for (MyLinkCategoryDTO category : categories) {
      if (category.getCatId() == null) continue;
      int key = category.getCatId().intValue();
      choices.addItem(category.getName(), String.valueOf(key));
      if (mode != Mode.MOVE && current != null && current.intValue() == key) {
        choices.setSelectedIndex(choices.getItemCount() - 1);
      }
    }
  }

  private MyLinkCategoryDTO currentCategory() {
    return categories.get(choices.getSelectedIndex() + 1);
  }

  private void showCategory() {
    name.setText(currentCategory().getName());
    description.setText(FavoritesPage.text(currentCategory().getDescription()));
  }

  static native boolean validAddress(String value) /*-{
    try {
      var url = new $wnd.URL(value);
      return (url.protocol === "https:" || url.protocol === "http:") && !!url.hostname;
    } catch (e) { return false; }
  }-*/;

  private void save() {
    if (busy) return;
    if (mode != Mode.MOVE && name.getText().trim().isEmpty()) {
      Snackbar.show(msg.required(), Snackbar.DELAY, Snackbar.WARNING);
      name.setFocus(true);
      return;
    }
    if (mode == Mode.EXTERNAL && !validAddress(address.getText().trim())) {
      Snackbar.show(msg.invalid(), Snackbar.DELAY, Snackbar.WARNING);
      address.setFocus(true);
      return;
    }
    if (links.isEmpty()) {
      MyLinkCategoryDTO category = new MyLinkCategoryDTO();
      if (mode == Mode.MANAGE) {
        category.setCatId(currentCategory().getCatId());
        category.setUserId(currentCategory().getUserId());
        category.setPosition(currentCategory().getPosition());
      }
      category.setName(name.getText().trim());
      category.setDescription(description.getText().trim());
      new Write<MyLinkCategoryDTO>() {
        @Override void send() { service.saveCategory(category, this); }
      }.attempt();
      return;
    }
    String key = choices.getSelectedValue();
    if (key == null || key.isEmpty()) {
      Snackbar.show(msg.choose(), Snackbar.DELAY, Snackbar.WARNING);
      return;
    }
    Double target = "-1".equals(key) ? null : Double.valueOf(key);
    new Write<MyLinkDTO>() {
      @Override void send() {
        MyLinkDTO link = MyLinkDTO.fromJSON(links.get(index).toJSON());
        if (mode != Mode.MOVE) {
          link.setName(name.getText().trim());
          link.setDescription(description.getText().trim());
        }
        if (mode == Mode.EXTERNAL) link.setUrl(address.getText().trim());
        link.setCategoryId(target);
        if (mode == Mode.EXTERNAL || mode == Mode.ADD) service.addLink(link, this);
        else service.updateLink(link, this);
      }
    }.attempt();
  }

  private abstract class Write<T> extends RestMethodCallbackOnlineOnly<T> {
    int index;
    abstract void send();

    @Override public void attempt() {
      super.attempt();
      setBusy(true);
      send();
    }

    @Override public void onSuccess(RestMethod method, T result) {
      super.onSuccess(method, result);
      if (++index < links.size()) {
        attempt();
        return;
      }
      setBusy(false);
      if (isAttached() && isVisible()) back();
      EventBus.getInstance().fireEvent(new FavoritesLoadEvent());
      Snackbar.show(mode == Mode.EXTERNAL || mode == Mode.ADD ? msg.favoriteAdded() : msg.saved(),
          Snackbar.DELAY, Snackbar.INFO);
    }

    @Override public void onFailure(RestMethod method, Throwable error) {
      setBusy(false);
      super.onFailure(method, error);
      if (index > 0 && method.getStatusCode() != 401 && method.getStatusCode() != 403) {
        EventBus.getInstance().fireEvent(new FavoritesLoadEvent());
        Snackbar.show(msg.partial(index), Snackbar.DELAY, Snackbar.WARNING);
      }
    }
  }

  private void setBusy(boolean value) {
    busy = value;
    submit.setEnabled(!value);
    remove.setEnabled(!value);
    choices.setEnabled(!value);
    name.setEnabled(!value);
    description.setEnabled(!value);
    address.setEnabled(!value);
  }

  @Override public boolean canLeave() { return !busy; }
}
