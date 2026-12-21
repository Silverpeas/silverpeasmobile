/*
 * Copyright (C) 2000 - 2026 Silverpeas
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
 * Silverpeas's FLOSS exception, and it is also available here:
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

package org.silverpeas.mobile.client.apps.discussion.pages;

import com.google.gwt.event.dom.client.KeyCodes;
import org.silverpeas.mobile.client.common.resources.UiConstants;
import org.silverpeas.mobile.client.common.resources.DiscussionConfig;
import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.user.client.Timer;
import java.util.Date;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Message;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Results;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import com.google.gwt.user.client.ui.TextBox;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.apps.favorites.pages.widgets.AddToFavoritesButton;
import org.silverpeas.mobile.client.components.base.widgets.SubscriptionButton;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Channel;

import java.util.ArrayList;
import java.util.List;

public class ChannelsPage extends DiscussionPage {

  private final TextBox searchBox = new TextBox();
  private final FlowPanel list = new FlowPanel();
  private final List<Channel> channels = new ArrayList<>();

  private final List<Message> hits = new ArrayList<>();
  private int revision;
  private int nextOffset;
  private boolean hasMore;
  private boolean searching;
  private boolean loaded;
  private final Timer debounce = new Timer() {
    @Override public void run() { search(0); }
  };

  private boolean loading;
  private final DiscussionLive live = new DiscussionLive(this, () -> {
    if (loading) return false;
    fetchChannels();
    return true;
  });
  private final Timer refresh = new Timer() {
    @Override public void run() {
      if (!loading && !elemental2.dom.DomGlobal.document.hidden) fetchChannels();
    }
  };

  private String targetChannel;
  private String targetMessage;

  public ChannelsPage(App app, String type, String target) {
    this(app);
    if ("DiscussionMessage".equals(type)) targetMessage = target;
    if ("DiscussionChannel".equals(type)) targetChannel = target;
  }

  public ChannelsPage(App app) {
    super(app, app.getApplicationInstance().getId());
    String label = app.getApplicationInstance().getLabel();
    title(label == null || label.isEmpty() ? msg.title() : label);
    AddToFavoritesButton favorite = new AddToFavoritesButton();
    favorite.init(instance, instance, ContentsTypes.Component.name(),
        label == null || label.isEmpty() ? msg.title() : label);
    addActionMenu(favorite);
    SubscriptionButton subscription = new SubscriptionButton();
    subscription.init(instance);
    addActionMenu(subscription);
    FlowPanel tools = new FlowPanel();
    tools.setStyleName("discussion-tools");
    searchBox.getElement().setAttribute("placeholder", msg.searchChannels());
    searchBox.getElement().setAttribute("aria-label", msg.searchChannels());
    searchBox.getElement().setAttribute("type", "search");
    elemental2.dom.HTMLInputElement input = jsinterop.base.Js.uncheckedCast(searchBox.getElement());
    searchBox.setMaxLength(DiscussionConfig.SEARCH);
    input.addEventListener("input", event -> queryChanged());
    searchBox.addKeyDownHandler(event -> {
      if (event.getNativeKeyCode() == KeyCodes.KEY_ENTER) {
        searchBox.setFocus(false);
        if (debounce.isRunning()) {
          debounce.cancel();
          search(0);
        }
      }
    });
    tools.add(searchBox);
    content.add(tools);
    content.add(list);
  }

  @Override void clearData() {
    live.close();
    refresh.cancel();
    loaded = false;
    resetSearch();
    list.clear();
    channels.clear();
  }

  @Override void reload() {
    super.reload();
    clearData();
    if (targetMessage != null) {
      String id = targetMessage;
      targetMessage = null;
      this.<Channel>call(cb -> service.messageChannel(instance, id, cb),
          channel -> new MessagesPage(getApp(), instance, channel, null, id).show(), () -> {});
      return;
    }
    live.open();
    refresh.scheduleRepeating(DiscussionConfig.REFRESH_MS);
    fetchChannels();
  }

  @Override public void hide() {
    clearData();
    super.hide();
  }

  @Override public void stop() {
    clearData();
    super.stop();
  }

  private void fetchChannels() {
    loading = true;
    this.<List<Channel>>call(cb -> service.channels(instance, cb), result -> {
      channels.clear();
      channels.addAll(result);
      if (!loaded) {
        loaded = true;
        queryChanged();
      } else if (query().isEmpty()) {
        render();
      } else if (!searching && !debounce.isRunning() && !hits.isEmpty()) {
        renderHits();
      }
      if (targetChannel != null) {
        String id = targetChannel;
        targetChannel = null;
        for (Channel channel : channels) {
          if (id.equals(channel.id)) {
            new MessagesPage(getApp(), instance, channel, null).show();
            return;
          }
        }
        status.setText(msg.denied());
      }
    }, () -> loading = false);
  }

  private String query() {
    return searchBox.getText().trim();
  }

  private void resetSearch() {
    revision++;
    debounce.cancel();
    searching = false;
    hits.clear();
    hasMore = false;
  }

  private void queryChanged() {
    resetSearch();
    list.clear();
    if (!loaded) return;
    if (query().isEmpty()) {
      render();
    } else {
      status.setText(msg.loading());
      debounce.schedule(UiConstants.SEARCH_DEBOUNCE_MS);
    }
  }

  private void search(int offset) {
    if (searching || !loaded || query().isEmpty()) return;
    int request = revision;
    String text = query();
    searching = true;
    this.<Results>call(cb -> service.search(instance, text, offset, cb), page -> {
      for (Message message : page.messages) {
        if (!message.deleted) hits.add(message);
      }
      nextOffset = (int) page.nextOffset;
      hasMore = page.hasMore && nextOffset > offset;
      renderHits();
    }, () -> searching = false, true, () -> request == revision);
  }

  private void renderHits() {
    list.clear();
    for (Message message : hits) {
      for (Channel channel : channels) {
        if (!message.conversationId.equals(channel.conversationId)) continue;
        String date = DateTimeFormat.getFormat(DateTimeFormat.PredefinedFormat.DATE_TIME_SHORT)
            .format(new Date((long) message.createdAt));
        String title = "# " + name(channel) + " · " + date;
        Button row = button(title + "\n" + excerpt(message.body, query()), () ->
            new MessagesPage(getApp(), instance, channel, null, message.id).show());
        row.setStyleName("discussion-channel discussion-pin-entry");
        list.add(row);
        break;
      }
    }
    status.setText(list.getWidgetCount() == 0 && !hasMore ? msg.noResults() : "");
    if (hasMore) list.add(button(msg.moreResults(), () -> search(nextOffset)));
  }

  private static native String excerpt(String body, String query) /*-{
    // Keep the readable label in the preview. The full message retains its links.
    var text = (body || "")
        .replace(/!?\[([^\]\n]*)\]\((?:[^()\n]|\([^()\n]*\))*\)/g, "$1")
        .replace(/<?(?:https?:\/\/|\/silverpeas\/)[^\s<>]+>?/gi, "")
        .replace(/\s+/g, " ").trim() || "🔗";

    var index = text.toLowerCase().indexOf(query.toLowerCase());
    var start = Math.max(0, index - @org.silverpeas.mobile.client.common.resources.UiConstants::SEARCH_CONTEXT_BEFORE);
    var end = start + Math.max(@org.silverpeas.mobile.client.common.resources.UiConstants::SEARCH_PREVIEW_LENGTH,
        query.length + @org.silverpeas.mobile.client.common.resources.UiConstants::SEARCH_CONTEXT_LENGTH);
    return (start ? "…" : "") + text.slice(start, end) + (text.length > end ? "…" : "");
  }-*/;

  private void render() {
    list.clear();
    for (boolean archived : new boolean[]{false, true}) {
      boolean heading = true;
      for (Channel channel : channels) {
        if (channel.archived != archived) {
          continue;
        }
        if (heading) {
          list.add(new Label(archived ? msg.archived() : msg.channels()));
          heading = false;
        }
        String counts = channel.unread > 0 ? " · " + (int) channel.unread + " " + msg.unread() : "";
        if (channel.mentions > 0) {
          counts += " · @" + (int) channel.mentions;
        }
        Button row = button("# " + name(channel) + counts,
            () -> new MessagesPage(getApp(), instance, channel, null).show());
        row.setStyleName(channel.unread > 0 ? "discussion-channel unread" : "discussion-channel");
        if (channel.description != null) {
          row.setTitle(channel.description);
        }
        list.add(row);
      }
    }
    status.setText(list.getWidgetCount() == 0 ? msg.empty() : "");
  }
}
