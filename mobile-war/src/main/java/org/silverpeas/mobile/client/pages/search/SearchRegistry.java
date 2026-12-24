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

package org.silverpeas.mobile.client.pages.search;

import com.google.gwt.core.client.GWT;
import com.google.gwt.resources.client.TextResource;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationShowContentEvent;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.components.attachments.AttachmentsManager;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.client.resources.ApplicationResources;
import org.silverpeas.mobile.shared.dto.ContentDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.navigation.Apps;
import org.silverpeas.mobile.shared.dto.news.NewsDTO;
import org.silverpeas.mobile.shared.dto.search.ResultDTO;
import java.util.ArrayList;
import java.util.List;

import static org.silverpeas.mobile.shared.dto.ContentsTypes.*;

/** Register an index type, its owning app and its mobile destination together. */
final class SearchRegistry {
  static final ApplicationResources icons = GWT.create(ApplicationResources.class);
  static final SearchMessages msg = GWT.create(SearchMessages.class);
  static final List<SearchRegistry> rules = new ArrayList<>();
  static {
    register(Apps.quickinfo, Publication, News, msg.news(), icons.news());
    register(Apps.blog, Publication, Publication, msg.blogs(), icons.blog());
    register(Apps.kmelia, Publication, Publication, msg.publications(), icons.publication());
    register(Apps.kmelia, Attachment, Attachment, msg.files(), null);
    register(Apps.kmelia, Node, Folder, msg.folders(), icons.folder());
    register(Apps.gallery, Node, Album, msg.albums(), icons.folder());
    for (ContentsTypes type : new ContentsTypes[]{Photo, Sound, Video, Streaming, Media}) {
      register(Apps.gallery, type, type, msg.media(), icons.mediaLib());
    }
    register(Apps.classifieds, Classified, Classified, msg.ads(), icons.classifieds());
    register(Apps.survey, QuestionContainer, QuestionContainer, msg.surveys(), icons.quizz());
    register(Apps.almanach, Event, Event, msg.events(), icons.calendar());
    register(null, Component, Component, msg.apps(), icons.workflow());
    register(null, Space, Space, msg.spaces(), null);
  }

  private final Apps app;
  private final ContentsTypes source;
  final ContentsTypes target;
  final String label;
  final TextResource icon;

  private SearchRegistry(Apps app, ContentsTypes source, ContentsTypes target,
      String label, TextResource icon) {
    this.app = app;
    this.source = source;
    this.target = target;
    this.label = label;
    this.icon = icon;
  }

  private static void register(Apps app, ContentsTypes source, ContentsTypes target,
      String label, TextResource icon) {
    rules.add(new SearchRegistry(app, source, target, label, icon));
  }

  static SearchRegistry resolve(ResultDTO row) {
    String type = row.getType();
    if (type == null || row.getComponentId() == null || row.getTitle() == null ||
        row.getTitle().trim().isEmpty() || row.getId() == null) return null;
    if (Folder.name().equals(type) || Album.name().equals(type)) type = Node.name();
    if ("CalendarEvent".equals(type)) type = Event.name();
    if (type.startsWith(Attachment.name())) {
      if (row.getTitle().matches("[0-9]+wysiwyg(_[a-zA-Z_-]+)?[.]txt")) return null;
      type = Attachment.name();
    }
    for (SearchRegistry rule : rules) {
      if (rule.source.name().equals(type) &&
          (rule.app == null || row.getComponentId().startsWith(rule.app.name()))) return rule;
    }
    return null;
  }

  TextResource icon(ResultDTO row) {
    if (target != Component) return icon;
    String id = row.getId();
    if (id.startsWith(Apps.kmelia.name())) return icons.ged();
    if (id.startsWith(Apps.gallery.name())) return icons.mediaLib();
    if (id.startsWith(Apps.webPages.name())) return icons.webpage();
    if (id.startsWith(Apps.hyperlink.name())) return icons.link();
    if (id.startsWith(Apps.formsOnline.name())) return icons.form();
    if (id.startsWith(Apps.resourcesManager.name())) return icons.bookonline();
    if (id.startsWith(Apps.orgchartGroup.name())) return icons.orgchartGroup();
    if (id.startsWith(Apps.questionReply.name())) return icons.faq();
    for (SearchRegistry rule : rules) {
      if (rule.app != null && id.startsWith(rule.app.name())) return rule.icon;
    }
    return icon;
  }

  void open(ResultDTO row) {
    if (target == Attachment) {
      int separator = row.getType().lastIndexOf('_');
      String language = separator < 0 ? "" : row.getType().substring(separator + 1);
      AttachmentsManager.viewDocument(row.getId(), language, row.getTitle());
      return;
    }
    ContentDTO content = new ContentDTO();
    content.setType(target.name());
    content.setInstanceId(target == Component || target == Space ? row.getId() : row.getComponentId());
    content.setId(row.getId());
    if (target == News) {
      new RestMethodCallbackOnlineOnly<NewsDTO>() {
        @Override public void attempt() {
          super.attempt();
          ServicesLocator.getServiceNews().getNewsByPubId(row.getComponentId(), row.getId(), this);
        }
        @Override public void onSuccess(RestMethod method, NewsDTO article) {
          super.onSuccess(method, article);
          content.setContributionId(article.getIdNews());
          navigate(content);
        }
      }.attempt();
    } else {
      if (target == Event) {
        String id = row.getId();
        String prefix = row.getComponentId() + ":CalendarEvent:";
        content.setContributionId(encodeEvent(id.startsWith(prefix) ? id : prefix + id));
      }
      navigate(content);
    }
  }

  // ServiceNavigation expects a Base64-encoded Silverpeas contribution identifier.
  private static native String encodeEvent(String id) /*-{
    return $wnd.btoa(id);
  }-*/;

  private static void navigate(ContentDTO content) {
    EventBus.getInstance().fireEvent(new NavigationShowContentEvent(content));
  }
}
