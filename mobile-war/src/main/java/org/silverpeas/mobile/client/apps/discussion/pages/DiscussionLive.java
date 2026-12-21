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

import org.silverpeas.mobile.client.common.resources.UiConstants;
import org.silverpeas.mobile.client.common.resources.DiscussionConfig;
import com.google.gwt.user.client.Timer;
import com.google.gwt.user.client.ui.Label;
import elemental2.dom.DomGlobal;
import elemental2.dom.EventListener;
import elemental2.dom.WebSocket;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** One authenticated Silverpeas event stream for the foreground discussion page. */
final class DiscussionLive {
  final Label indicator = new Label();
  private final DiscussionPage page;
  private final BooleanSupplier refresh;
  private final String tab = "mobile-" + System.currentTimeMillis() + "-" + (int)(Math.random() * 1000000);
  private String channel;
  private String thread;
  private boolean archived;
  private boolean active;
  private int generation;
  private WebSocket socket;
  private int delay;
  private long lastSent;
  private boolean pending;
  private Boolean queued;
  private final Map<String, String> names = new LinkedHashMap<>();
  private final Map<String, Double> revisions = new LinkedHashMap<>();
  private final Map<String, Double> expires = new LinkedHashMap<>();
  private final Timer retry = new Timer() {
    public void run() { connect(); }
  };
  private final Timer changed = new Timer() {
    public void run() {
      if (active && !DomGlobal.document.hidden && !refresh.getAsBoolean()) schedule(UiConstants.BUSY_RETRY_MS);
    }
  };
  private final Timer idle = new Timer() {
    public void run() { input(false); }
  };
  private final Timer expiry = new Timer() {
    public void run() { render(); }
  };
  private final EventListener visibility = event -> {
    if (DomGlobal.document.hidden) disconnect();
    else {
      changed.schedule(1);
      connect();
    }
  };

  DiscussionLive(DiscussionPage page, BooleanSupplier refresh) {
    this.page = page;
    this.refresh = refresh;
    indicator.setStyleName("discussion-typing");
    indicator.getElement().setAttribute("role", "status");
    indicator.setVisible(false);
  }

  void scope(String channel, String thread, boolean archived) {
    this.channel = channel;
    this.thread = thread;
    this.archived = archived;
  }

  void open() {
    active = true;
    if (channel != null) listenForPush();
    delay = DiscussionConfig.LIVE_INITIAL_MS;
    DomGlobal.document.addEventListener("visibilitychange", visibility);
    connect();
  }

  void close() {
    active = false;
    removePushListener();
    DomGlobal.document.removeEventListener("visibilitychange", visibility);
    disconnect();
  }

  private native void listenForPush() /*-{
    $wnd.activeDiscussion = this;
    var live = this;
    $wnd.checkDiscussionPush = $entry(function(instance, message, show) {
      live.@org.silverpeas.mobile.client.apps.discussion.pages.DiscussionLive::checkPush(*)(instance, message, show);
    });
  }-*/;

  private native void removePushListener() /*-{
    if ($wnd.activeDiscussion === this) {
      delete $wnd.activeDiscussion;
      delete $wnd.checkDiscussionPush;
    }
  }-*/;

  private void checkPush(String instance, String message, com.google.gwt.core.client.JavaScriptObject show) {
    if (!active || DomGlobal.document.hidden || !page.instance.equals(instance)) {
      display(show);
      return;
    }
    page.service.messageChannel(instance, message,
        new RestCallback<org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Channel>() {
          public void onSuccess(RestMethod method, org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Channel target) {
            if (!active || DomGlobal.document.hidden || !channel.equals(target.id)) display(show);
          }
          public void onFailure(RestMethod method, Throwable error) {
            if (method == null || method.getStatusCode() != 403 && method.getStatusCode() != 404) display(show);
          }
        });
  }

  private static native void display(com.google.gwt.core.client.JavaScriptObject show) /*-{
    show();
  }-*/;

  private void disconnect() {
    generation++;
    retry.cancel();
    changed.cancel();
    input(false);
    if (socket != null) {
      socket.close();
      socket = null;
    }
    names.clear();
    revisions.clear();
    expires.clear();
    render();
  }

  private void reconnect() {
    disconnect();
    if (active && !DomGlobal.document.hidden) {
      retry.schedule(delay);
      delay = Math.min(delay * 2, DiscussionConfig.LIVE_MAX_MS);
    }
  }

  private void connect() {
    if (!active || DomGlobal.document.hidden) return;
    int current = ++generation;
    page.service.liveToken(page.instance, new RestCallback<String>() {
      public void onFailure(RestMethod method, Throwable error) {
        if (generation == current) reconnect();
      }
      public void onSuccess(RestMethod method, String token) {
        if (generation != current) return;
        try {
          String scheme = "https:".equals(DomGlobal.location.protocol) ? "wss://" : "ws://";
          socket = new WebSocket(scheme + DomGlobal.location.host + "/silverpeas/ws/" +
              com.google.gwt.http.client.URL.encodePathSegment(token) + "/sse/common");
          socket.addEventListener("open", event -> {
            if (generation == current) {
              delay = DiscussionConfig.LIVE_INITIAL_MS;
              changed.schedule(UiConstants.UPDATE_COALESCE_MS);
            }
          });
          socket.addEventListener("close", event -> {
            if (generation == current) reconnect();
          });
          socket.addEventListener("message", event -> {
            if (generation == current) receive(event, page.instance, channel, thread);
          });
        } catch (RuntimeException error) {
          reconnect();
        }
      }
    });
  }

  private native void receive(elemental2.dom.Event event, String instance, String scope, String root) /*-{
    try {
      var message = JSON.parse(event.data);
      if (message.name !== "DISCUSSION_CHANGED" && message.name !== "DISCUSSION_TYPING") return;
      var data = JSON.parse(message.data);
      if (data.instanceId !== instance) return;
      if (message.name === "DISCUSSION_CHANGED") {
        this.@org.silverpeas.mobile.client.apps.discussion.pages.DiscussionLive::invalidate()();
      } else if (scope === (data.channelScope || "main") && (root || "") === (data.threadRootId || "") &&
          Number.isFinite(data.revision) && Number.isFinite(data.ttl)) {
        this.@org.silverpeas.mobile.client.apps.discussion.pages.DiscussionLive::typing(Ljava/lang/String;Ljava/lang/String;DD)(data.userId, data.name, data.revision, data.ttl);
      }
    } catch (ignore) {  }
  }-*/;

  private void invalidate() {
    if (!changed.isRunning()) changed.schedule(UiConstants.UPDATE_COALESCE_MS);
  }

  private void typing(String id, String name, double revision, double ttl) {
    if (archived || id == null || name == null || SpMobil.getUser() == null ||
        id.equals(SpMobil.getUser().getId()) || revisions.getOrDefault(id, -1d) >= revision) return;
    revisions.put(id, revision);
    names.put(id, name);
    expires.put(id, System.currentTimeMillis() + Math.min(ttl, DiscussionConfig.TYPING_TTL_MS));
    render();
  }

  private void render() {
    expiry.cancel();
    long now = System.currentTimeMillis();
    int next = DiscussionConfig.TYPING_TTL_MS;
    StringBuilder shown = new StringBuilder();
    for (String id : expires.keySet()) {
      int remaining = (int)(expires.get(id) - now);
      if (remaining <= 0) names.remove(id);
      else next = Math.min(next, remaining);
    }
    expires.keySet().retainAll(names.keySet());
    indicator.setVisible(!names.isEmpty());
    if (names.isEmpty()) return;
    for (String name : names.values()) {
      if (shown.length() > 0) shown.append(", ");
      shown.append(name);
    }
    indicator.setText(names.size() == 1 ? page.msg.typingOne(shown.toString()) : page.msg.typingMany(shown.toString()));
    expiry.schedule(next);
  }

  void input(boolean writing) {
    idle.cancel();
    if (!writing) {
      if (lastSent != 0) signal(false);
      lastSent = 0;
    } else if (active && !archived && !DomGlobal.document.hidden) {
      long now = System.currentTimeMillis();
      if (now - lastSent >= DiscussionConfig.TYPING_INTERVAL_MS) {
        lastSent = now;
        signal(true);
      }
      idle.schedule(DiscussionConfig.TYPING_IDLE_MS);
    }
  }

  // Serialize start/stop so that a delayed start cannot overtake the stop.
  private void signal(boolean writing) {
    if (pending) {
      queued = writing;
      return;
    }
    pending = true;
    page.service.typing(page.instance, channel, thread, tab, writing, new RestCallback<Void>() {
      public void onSuccess(RestMethod method, Void result) { complete(); }
      public void onFailure(RestMethod method, Throwable error) { complete(); }
      private void complete() {
        pending = false;
        Boolean next = queued;
        queued = null;
        if (next != null) signal(next);
      }
    });
  }
}
