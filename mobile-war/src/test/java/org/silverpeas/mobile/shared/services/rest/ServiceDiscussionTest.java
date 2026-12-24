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

package org.silverpeas.mobile.shared.services.rest;

import org.junit.jupiter.api.Test;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class ServiceDiscussionTest {
  private final RecordingService service = new RecordingService();

  @Test void notificationSettingsAreScopedToTheChannel() {
    service.messageChannel("discussion42", "m1", null);
    check("GET", "messages/m1/channel", null);
    service.preferences("discussion42", "main", null);
    check("GET", "channels/main/notifications", null);
    service.savePreferences("discussion42", "main", "MENTIONS", null, null);
    check("PUT", "channels/main/notifications", "{\"mode\":\"MENTIONS\"}");
    service.savePreferences("discussion42", "main", "ALL", false, null);
    check("PUT", "channels/main/notifications", "{\"mode\":\"ALL\",\"desktop\":false}");
  }

  @Test void channelAndThreadHistoryHaveSeparateCursors() {
    service.channels("discussion42", null);
    check("GET", "channels", null);
    service.history("discussion42", "main", null, 0, null);
    check("GET", "channels/main/messages", null);
    service.history("discussion42", "main", "abc", 100, null);
    check("GET", "messages/abc/replies?before=100", null);
  }

  @Test void updatesRequestCurrentMessagesAndCursor() {
    service.updates("discussion42", "main", null, 48, List.of("a", "b"), null);
    check("GET", "channels/main/updates?after=48&id=a&id=b", null);
    service.updates("discussion42", "main", "root", 48, List.of("reply"), null);
    check("GET", "messages/root/updates?after=48&id=reply", null);
  }

  @Test void textAndReplyUseAuthenticatedJsonRequests() {
    service.publish("discussion42", "main", null, "A\n\"B\"", null, null);
    check("POST", "channels/main/messages", "{\"body\":\"A\\n\\\"B\\\"\"}");
    service.publish("discussion42", "main", "abc", "Merci", null, null);
    check("POST", "messages/abc/replies", "{\"body\":\"Merci\"}");
  }

  @Test void readAndLikeUseServerIdentifiers() {
    service.visible("discussion42", "main", List.of("a", "c"), null);
    check("POST", "channels/main/visible", "[\"a\",\"c\"]");
    service.like("discussion42", "abc", false, null);
    check("POST", "messages/abc/like", "{\"liked\":false}");
  }

  @Test void changesUseTheDisplayedMessageVersion() {
    service.edit("discussion42", "abc", 0, "A\n\"B\"", null);
    check("PUT", "messages/abc", "{\"version\":0,\"body\":\"A\\n\\\"B\\\"\"}");
    service.remove("discussion42", "abc", 12, null);
    check("DELETE", "messages/abc?version=12", null);
  }

  @Test void searchCoversAllAccessibleChannels() {
    service.search("discussion42", "budget", 20, null);
    check("GET", "search?q=budget&offset=20", null);
  }

  @Test void channelResourcesUseTheChosenChannel() {
    service.participants("discussion42", "abc", null);
    check("GET", "channels/abc/participants", null);
    service.publications("discussion42", "abc", null);
    check("GET", "channels/abc/publications", null);
    service.sharedFiles("discussion42", "abc", null);
    check("GET", "channels/abc/files", null);
  }

  @Test void pinsAndOriginalMessageStayInTheSelectedChannel() {
    service.pins("discussion42", "abc", null);
    check("GET", "channels/abc/pins", null);
    service.context("discussion42", "abc", "m42", null);
    check("GET", "channels/abc/messages/m42/context", null);
  }

  private void check(String method, String path, String body) {
    assertEquals(method, service.method);
    assertEquals("/silverpeas/services/discussion/discussion42/" + path, service.url);
    assertEquals(body, service.body);
    assertTrue(service.useSession);
  }

  private static class RecordingService extends ServiceDiscussion {
    String method, url;
    Object body;
    boolean useSession;

    @Override public String encode(String param) {
      return param;
    }

    @Override protected <T> void requestJson(String method, String url, Object body,
        Function<Object, T> mapper, RestCallback<T> callback, boolean useSession) {
      this.method = method;
      this.url = url;
      this.body = body;
      this.useSession = useSession;
    }
  }
}
