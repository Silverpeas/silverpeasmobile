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

import elemental2.core.Global;
import org.silverpeas.mobile.shared.dto.survey.VoteDTO;
import org.silverpeas.mobile.shared.dto.suggestionbox.IdeaDTO;
import elemental2.dom.File;
import elemental2.dom.FormData;
import jsinterop.base.Js;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.*;

import java.util.List;

public class ServiceDiscussion extends AbstractService {
  private String base(String instance) {
    return "/silverpeas/services/discussion/" + encode(instance);
  }

  private String channel(String instance, String channel) {
    return base(instance) + "/channels/" + encode(channel);
  }

  private String messages(String instance, String channel, String root) {
    return root == null ? channel(instance, channel) + "/messages"
        : base(instance) + "/messages/" + encode(root) + "/replies";
  }

  public void channels(String instance, RestCallback<List<Channel>> callback) {
    get(base(instance) + "/channels", data -> mapArray(data, Js::uncheckedCast), callback);
  }

  public void mentions(String instance, String channel, RestCallback<List<Participant>> callback) {
    get(channel(instance, channel) + "/mentions", data -> mapArray(data, Js::uncheckedCast), callback);
  }

  public void participants(String instance, String channel, RestCallback<List<Participant>> callback) {
    get(channel(instance, channel) + "/participants", data -> mapArray(data, Js::uncheckedCast), callback);
  }

  public void search(String instance, String query, int offset, RestCallback<Results> callback) {
    get(base(instance) + "/search?q=" + encode(query) + "&offset=" + offset, Js::uncheckedCast, callback);
  }

  public void publications(String instance, String channel, RestCallback<List<Publication>> callback) {
    get(channel(instance, channel) + "/publications", data -> mapArray(data, Js::uncheckedCast), callback);
  }

  public void sharedFiles(String instance, String channel, RestCallback<List<Attachment>> callback) {
    get(channel(instance, channel) + "/files", data -> mapArray(data, Js::uncheckedCast), callback);
  }

  public void pins(String instance, String channel, RestCallback<List<Pin>> callback) {
    get(channel(instance, channel) + "/pins", data -> mapArray(data, Js::uncheckedCast), callback);
  }

  public void context(String instance, String channel, String id, RestCallback<Page> callback) {
    get(channel(instance, channel) + "/messages/" + encode(id) + "/context", Js::uncheckedCast, callback);
  }

  public void history(String instance, String channel, String root, long before, RestCallback<Page> callback) {
    String query = before > 0 ? "?before=" + before : "";
    get(messages(instance, channel, root) + query, Js::uncheckedCast, callback);
  }

  public void updates(String instance, String channel, String root, long after,
      List<String> ids, RestCallback<Page> callback) {
    String path = root == null ? channel(instance, channel) : base(instance) + "/messages/" + encode(root);
    StringBuilder url = new StringBuilder(path + "/updates?after=" + after);
    for (String id : ids) {
      url.append("&id=").append(encode(id));
    }
    get(url.toString(), Js::uncheckedCast, callback);
  }

  public static boolean isImage(File file) {
    return file.type != null && file.type.matches("image/(jpeg|png|gif)");
  }

  public void publish(String instance, String channel, String root, String text, List<File> files,
      RestCallback<Void> callback) {
    String url = messages(instance, channel, root);
    if (files == null || files.isEmpty()) {
      post(url, "{\"body\":\"" + escapeJson(text) + "\"}", ignored -> null, callback);
      return;
    }
    FormData form = new FormData();
    form.append("body", text);
    for (File file : files) {
      boolean image = isImage(file);
      form.append(image ? "images" : "files", file, file.name);
    }
    requestJson("POST", url, form, ignored -> null, callback);
  }

  public void edit(String instance, String id, long version, String text, RestCallback<Void> callback) {
    put(base(instance) + "/messages/" + encode(id),
        "{\"version\":" + version + ",\"body\":\"" + escapeJson(text) + "\"}", ignored -> null, callback);
  }

  public void remove(String instance, String id, long version, RestCallback<Void> callback) {
    delete(base(instance) + "/messages/" + encode(id) + "?version=" + version,
        null, ignored -> null, callback);
  }

  public void like(String instance, String id, boolean liked, RestCallback<Likes> callback) {
    post(base(instance) + "/messages/" + encode(id) + "/like",
        "{\"liked\":" + liked + "}", Js::uncheckedCast, callback);
  }

  public void messageChannel(String instance, String id, RestCallback<Channel> callback) {
    get(base(instance) + "/messages/" + encode(id) + "/channel", Js::uncheckedCast, callback);
  }

  public void preferences(String instance, String scope, RestCallback<Preferences> callback) {
    get(channel(instance, scope) + "/notifications", Js::uncheckedCast, callback);
  }

  public void savePreferences(String instance, String scope, String mode, Boolean desktop,
      RestCallback<Void> callback) {
    String body = "{\"mode\":\"" + escapeJson(mode) + "\"" +
        (desktop == null ? "" : ",\"desktop\":" + desktop) + "}";
    put(channel(instance, scope) + "/notifications", body, ignored -> null, callback);
  }

  public void ideaOptions(String instance, String scope, RestCallback<List<IdeaDTO.Choice>> callback) {
    get(channel(instance, scope) + "/ideas", data -> mapArray(data, Js::uncheckedCast), callback);
  }

  public void createIdea(String instance, String scope, IdeaDTO.Request idea,
      RestCallback<IdeaDTO.Idea> callback) {
    post(channel(instance, scope) + "/ideas", Global.JSON.stringify(Js.asAny(idea)),
        Js::uncheckedCast, callback);
  }

  public void voteOptions(String instance, String scope, RestCallback<List<VoteDTO.Choice>> callback) {
    get(channel(instance, scope) + "/votes", data -> mapArray(data, Js::uncheckedCast), callback);
  }

  public void createVote(String instance, String scope, VoteDTO.Request vote, RestCallback<Void> callback) {
    post(channel(instance, scope) + "/votes", Global.JSON.stringify(Js.asAny(vote)), ignored -> null, callback);
  }

  public void eventOptions(String instance, String scope, RestCallback<EventOptions> callback) {
    get(channel(instance, scope) + "/events", Js::uncheckedCast, callback);
  }

  public void createEvent(String instance, String scope, EventRequest event, RestCallback<Void> callback) {
    post(channel(instance, scope) + "/events", Global.JSON.stringify(Js.asAny(event)),
        ignored -> null, callback);
  }

  public void visioOptions(String instance, String scope, RestCallback<VisioOptions> callback) {
    get(channel(instance, scope) + "/visio", Js::uncheckedCast, callback);
  }

  public void createVisio(String instance, String scope, String root, String title,
      RestCallback<String> callback) {
    String body = "{\"title\":\"" + escapeJson(title) + "\""
        + (root == null ? "" : ",\"threadRootId\":\"" + escapeJson(root) + "\"") + "}";
    post(channel(instance, scope) + "/visio", body,
        data -> Js.asPropertyMap(data).getAsAny("url").asString(), callback);
  }

  public void liveToken(String instance, RestCallback<String> callback) {
    post(base(instance) + "/live-token", "{}", data ->
        Js.asPropertyMap(data).getAsAny("token").asString(), callback);
  }

  public void typing(String instance, String scope, String root, String tab, boolean active,
      RestCallback<Void> callback) {
    String path = channel(instance, scope) + "/typing?tab=" + encode(tab) + "&active=" + active;
    if (root != null) path += "&threadRootId=" + encode(root);
    post(path, "{}", ignored -> null, callback);
  }

  public void visible(String instance, String channel, List<String> ids, RestCallback<Void> callback) {
    post(channel(instance, channel) + "/visible", toJsonArray(ids), ignored -> null, callback);
  }
}
