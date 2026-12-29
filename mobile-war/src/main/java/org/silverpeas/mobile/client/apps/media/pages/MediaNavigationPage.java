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

package org.silverpeas.mobile.client.apps.media.pages;

import org.silverpeas.mobile.client.components.SearchField;
import com.google.gwt.core.client.GWT;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.ui.HTML;
import com.google.gwt.user.client.ui.Widget;
import org.silverpeas.mobile.client.apps.favorites.pages.widgets.AddToFavoritesButton;
import org.silverpeas.mobile.client.apps.media.events.app.MediasLoadMediaItemsEvent;
import org.silverpeas.mobile.client.apps.media.events.pages.navigation.AbstractMediaNavigationPagesEvent;
import org.silverpeas.mobile.client.apps.media.events.pages.navigation.MediaItemClickEvent;
import org.silverpeas.mobile.client.apps.media.events.pages.navigation.MediaNavigationPagesEventHandler;
import org.silverpeas.mobile.client.apps.media.pages.widgets.AddMediaButton;
import org.silverpeas.mobile.client.apps.media.pages.widgets.AlbumItem;
import org.silverpeas.mobile.client.apps.media.pages.widgets.MediaItem;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.Notification;
import org.silverpeas.mobile.client.common.app.View;
import org.silverpeas.mobile.client.common.navigation.LinksManager;
import com.google.gwt.user.client.ui.*;
import com.google.gwt.storage.client.Storage;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.media.resources.MediaMessages;
import org.silverpeas.mobile.shared.dto.media.*;
import java.util.ArrayList;
import org.silverpeas.mobile.client.components.base.LoadingItem;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.components.base.events.page.DataLoadedEvent;
import org.silverpeas.mobile.client.components.base.events.page.LoadingDataFinishEvent;
import org.silverpeas.mobile.client.components.base.events.page.MoreDataLoadedEvent;
import org.silverpeas.mobile.client.components.base.widgets.ShareButton;
import org.silverpeas.mobile.shared.dto.BaseDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.RightDTO;
import org.silverpeas.mobile.shared.dto.media.AlbumDTO;
import org.silverpeas.mobile.shared.dto.media.MediaDTO;

import java.util.List;

public class MediaNavigationPage extends PageContent implements View, MediaNavigationPagesEventHandler {

  private static MediaNavigationPageUiBinder uiBinder = GWT.create(MediaNavigationPageUiBinder.class);
  @UiField com.google.gwt.user.client.ui.FlowPanel searchField;
  @UiField FlowPanel browser, albums, tools, options, list;
  @UiField TextBox search;
  @UiField Label heading, count, empty;
  @UiField Button filter, toggle;
  @UiField ListBox type, sort;
  private final MediaMessages msg = GWT.create(MediaMessages.class);
  private final List<AlbumDTO> folders = new ArrayList<>();
  private final List<MediaDTO> media = new ArrayList<>();
  private final List<MediaDTO> displayed = new ArrayList<>();
  private final List<PhotoDTO> photos = new ArrayList<>();
  private boolean rows;
  private boolean refreshOnReturn;
  private MediaNavigationPage parentAlbum;
  private String key;

  @UiField
  HTML introduction;
  private AddMediaButton buttonImport = new AddMediaButton();
  private LoadingItem endline = new LoadingItem();
  private String rootAlbumId, instanceId;
  private RightDTO rights;
  private AlbumDTO root;
  private AddToFavoritesButton favorite = new AddToFavoritesButton();
  private ShareButton share = new ShareButton();

  interface MediaNavigationPageUiBinder extends UiBinder<Widget, MediaNavigationPage> {
  }

  public MediaNavigationPage() {
    initWidget(uiBinder.createAndBindUi(this));
    browser.setVisible(false);
    browser.add(endline);
    SearchField.attach(searchField, search);
    search.getElement().setAttribute("placeholder", msg.searchAlbums());
    search.getElement().setAttribute("aria-label", msg.searchAlbums());
    search.getElement().setAttribute("type", "search");
    watchSearch(search.getElement());
    heading.setText(msg.albums());
    filter.setText(msg.filter());
    options.setVisible(false);
    filter.getElement().setAttribute("aria-expanded", "false");
    filter.addClickHandler(e -> {
      options.setVisible(!options.isVisible());
      filter.getElement().setAttribute("aria-expanded", String.valueOf(options.isVisible()));
    });
    for (String label : new String[]{msg.allTypes(), msg.photos(), msg.videos(), msg.audio(), msg.streaming()})
      type.addItem(label);
    for (String label : new String[]{msg.order(), msg.byTitle(), msg.byDate()}) sort.addItem(label);
    type.getElement().setAttribute("aria-label", msg.allTypes());
    sort.getElement().setAttribute("aria-label", msg.order());
    type.addChangeHandler(e -> renderMedia());
    sort.addChangeHandler(e -> renderMedia());
    toggle.addClickHandler(e -> {
      rows = !rows;
      applyLayout();
      try {
        Storage store = Storage.getLocalStorageIfSupported();
        if (store != null) store.setItem(key, Boolean.toString(rows));
      } catch (RuntimeException ignored) { /* private browsing */ }
    });
    EventBus.getInstance().addHandler(AbstractMediaNavigationPagesEvent.TYPE, this);
  }

  public void init(String instanceId, String rootAlbumId, RightDTO rights) {
    Notification.activityStart();
    this.instanceId = instanceId;
    key = "spmobile.gallery.rows:" + GWT.getHostPageBaseURL() + ":" + instanceId + ":" + SpMobil.getUser().getId();
    try {
      Storage store = Storage.getLocalStorageIfSupported();
      rows = store != null && Boolean.parseBoolean(store.getItem(key));
    } catch (RuntimeException ignored) { /* grid by default */ }
    applyLayout();
    this.rootAlbumId = rootAlbumId;
    setApplicationRoot(rootAlbumId == null || "0".equals(rootAlbumId));
    this.rights = rights;
    buttonImport.init(instanceId, rootAlbumId);
    buttonImport.setId("import");
    buttonImport.setCallback(() -> {
      for (MediaNavigationPage page = parentAlbum; page != null; page = page.parentAlbum) {
        page.refreshOnReturn = true;
      }
    });
    EventBus.getInstance().fireEvent(new MediasLoadMediaItemsEvent(instanceId, rootAlbumId));
  }

  @Override
  public void loadedDataEvent(final DataLoadedEvent event) {
    if (!isVisible() || !matches(event.getLocationId())) return;
    folders.clear();
    media.clear();
    browser.setVisible(true);
    if (root != null) {
      populateList(event.getData());
      Notification.activityStop();
      return;
    }
    if (rights.getWriter() || rights.getPublisher() || rights.getManager()) {
      if (rootAlbumId != null) {
        addActionShortcut(buttonImport);
      }
    }
    List<BaseDTO> dataItems = event.getData();
    populateList(dataItems);

    if (root.getId() == null) {
      favorite.init(instanceId, instanceId, ContentsTypes.Component.name(), root.getName());
      share.init(root.getName(), root.getName(), LinksManager.createApplicationPermalink(instanceId));
      introduction.setHTML(getApp().getApplicationInstance().getIntroduction());
    } else {
      favorite.init(instanceId, root.getId(), ContentsTypes.Album.name(), root.getName());
      share.init(root.getName(), root.getName(),LinksManager.createAlbumPermalink(instanceId, root.getId()));
    }
    addActionMenu(favorite);
    addActionMenu(share);

    Notification.activityStop();
  }

  @Override
  public void loadedMoreDataEvent(final MoreDataLoadedEvent event) {
    if (matches(event.getLocationId()) && root != null) populateList(event.getData());
  }

  @Override
  public void setVisible(boolean visible) {
    super.setVisible(visible);
    if (visible && refreshOnReturn) {
      refreshOnReturn = false;
      EventBus.getInstance().fireEvent(new MediasLoadMediaItemsEvent(instanceId, rootAlbumId));
    }
  }

  private int scrollTop;

  @Override
  public void hide() {
    scrollTop = com.google.gwt.user.client.Window.getScrollTop();
  }

  @Override
  protected void onLoad() {
    super.onLoad();
    if (scrollTop > 0) com.google.gwt.core.client.Scheduler.get().scheduleDeferred(() -> {
      if (isVisible()) com.google.gwt.user.client.Window.scrollTo(0, scrollTop);
    });
  }

  private boolean matches(String id) {
    return rootAlbumId == null ? id == null : rootAlbumId.equals(id);
  }

  @Override
  public void finishLoadingData(final LoadingDataFinishEvent loadingDataFinishEvent) {
    if (root != null) {
      endline.hide();
    }
  }

  private void populateList(final List<BaseDTO> dataItems) {
    int previousFolders = folders.size();
    int previousMedia = media.size();
    for (BaseDTO dataItem : dataItems) {
      if (dataItem instanceof AlbumDTO) {
        if (((AlbumDTO) dataItem).getRoot()) {
          setPageTitle(com.google.gwt.safehtml.shared.SafeHtmlUtils.htmlEscape(((AlbumDTO) dataItem).getName()));
          root = (AlbumDTO) dataItem;
        } else {
          folders.add((AlbumDTO) dataItem);
        }
      } else if (dataItem instanceof MediaDTO) media.add((MediaDTO) dataItem);
    }
    if (previousFolders == 0 || previousFolders != folders.size()) renderAlbums();
    if (previousMedia > 0 && type.getSelectedIndex() == 0 && sort.getSelectedIndex() == 0) {
      for (int i = previousMedia; i < media.size(); i++) appendMedia(media.get(i));
      count.setText(msg.manyMedia(media.size()));
    } else {
      renderMedia();
    }
  }

  private native void watchSearch(com.google.gwt.dom.client.Element input) /*-{
    var self = this;
    input.oninput = $entry(function() {
      self.@org.silverpeas.mobile.client.apps.media.pages.MediaNavigationPage::renderAlbums()();
    });
  }-*/;

  private void renderAlbums() {
    albums.clear();
    String query = search.getText().trim().toLowerCase();
    searchField.setVisible(!folders.isEmpty());
    heading.setVisible(!folders.isEmpty());
    for (AlbumDTO folder : folders) {
      if (!folder.getName().toLowerCase().contains(query)) continue;
      AlbumItem item = new AlbumItem();
      item.setData(folder);
      albums.add(item);
    }
    if (!folders.isEmpty() && albums.getWidgetCount() == 0) albums.add(new Label(msg.noMatch()));
  }

  private void applyLayout() {
    list.setStyleName(rows ? "gallery-rows" : "gallery-grid");
    toggle.setStyleName(rows ? "gallery-to-grid" : "gallery-to-list");
    toggle.getElement().setAttribute("aria-label", rows ? msg.grid() : msg.list());
  }

  private String dateKey(MediaDTO item) {
    String d = item.getCreationDate();
    return d == null || d.length() != 10 ? "" : d.substring(6) + d.substring(3,5) + d.substring(0,2);
  }

  private void renderMedia() {
    List<MediaDTO> visible = new ArrayList<>();
    for (MediaDTO item : media) {
      int kind = item instanceof PhotoDTO ? 1 : item instanceof VideoDTO ? 2 : item instanceof SoundDTO ? 3 : 4;
      if (type.getSelectedIndex() == 0 || type.getSelectedIndex() == kind) visible.add(item);
    }
    if (sort.getSelectedIndex() == 1) visible.sort((a,b) -> MediaItem.title(a).compareToIgnoreCase(MediaItem.title(b)));
    if (sort.getSelectedIndex() == 2) visible.sort((a,b) -> dateKey(b).compareTo(dateKey(a)));
    filter.setStyleDependentName("active", type.getSelectedIndex() != 0 || sort.getSelectedIndex() != 0);
    tools.setVisible(!media.isEmpty());
    options.setVisible(!media.isEmpty() && options.isVisible());
    count.setText(visible.size() == 1 ? msg.oneMedia() : msg.manyMedia(visible.size()));
    empty.setVisible(visible.isEmpty() && (folders.isEmpty() || !media.isEmpty()));
    empty.setText(!media.isEmpty() ? msg.noMatch() : rootAlbumId == null ? msg.noAlbums() : msg.noMedia());
    displayed.clear();
    photos.clear();
    list.clear();
    for (MediaDTO dto : visible) appendMedia(dto);
  }

  private void appendMedia(MediaDTO dto) {
    displayed.add(dto);
    if (dto instanceof PhotoDTO) photos.add((PhotoDTO) dto);
    MediaItem item = new MediaItem();
    item.setData(dto);
    list.add(item);
  }

  @Override
  public void stop() {
    EventBus.getInstance().removeHandler(AbstractMediaNavigationPagesEvent.TYPE, this);
    super.stop();
  }

  @Override
  public void onMediaItemClicked(final MediaItemClickEvent event) {
    if (isVisible()) {
      if (event.getMediaItem() instanceof AlbumDTO) {
        showAlbum((AlbumDTO) event.getMediaItem());
      }
      else if (event.getMediaItem() instanceof PhotoDTO) {
        GalleryViewer.open(getApp(), photos, (PhotoDTO) event.getMediaItem());
      } else {
        MediaPlayerPage.open(getApp(), displayed, (MediaDTO) event.getMediaItem());
      }
    }
  }

  private void showAlbum(final AlbumDTO album) {
    MediaNavigationPage page = new MediaNavigationPage();
    page.parentAlbum = this;
    page.setApp(getApp());
    page.init(instanceId, album.getId(), rights);
    page.show();
  }
}
