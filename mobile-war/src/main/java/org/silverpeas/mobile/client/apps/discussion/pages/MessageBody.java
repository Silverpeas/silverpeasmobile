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

import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Node;
import com.google.gwt.dom.client.Element;
import elemental2.promise.Promise;
import com.google.gwt.regexp.shared.MatchResult;
import com.google.gwt.regexp.shared.RegExp;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.user.client.ui.FlowPanel;
import elemental2.dom.DomGlobal;
import elemental2.dom.URL;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.common.ShortCutRouter;
import org.silverpeas.mobile.client.common.navigation.LinksManager;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.client.apps.discussion.resources.DiscussionMessages;

/** Render message text without interpreting user-provided HTML. */
final class MessageBody extends FlowPanel {
  private final DiscussionMessages msg;

  private static Promise<Void> loading;
  private final MessagesPage page;
  private boolean quoteStart;
  private final boolean meetingInvitation;
  private final boolean contributionAnnouncement;
  private Node placeholder;

  static void prepare(Runnable ready) {
    if (loading == null) loading = loadRenderer(ResourcesManager.getParam("applicationPath", "/silverpeas"),
        ResourcesManager.getParam("markdownScript"));
    loading.then(ignored -> {
      ready.run();
      return null;
    });
  }

  // Load the same restricted Markdown dialect as the desktop editor, once per session.
  private static native Promise<Void> loadRenderer(String context, String markdownScript) /*-{
    var base = context + '/util/javaScript/richEditor/';
    function load(file) {
      return new $wnd.Promise(function(resolve, reject) {
        var script = $doc.createElement('script');
        script.onload = function() { resolve(); };
        script.onerror = reject;
        script.src = file;
        $doc.head.appendChild(script);
      });
    }

    var parser = $wnd.markdownit ? $wnd.Promise.resolve()
        : (markdownScript ? load(markdownScript) : $wnd.Promise.reject());
    return parser.then(function() {
      if (!$wnd.SilverpeasMarkdown) return load(base + 'silverpeas-markdown.js');
    }).then(function() {
      if (!$wnd.SilverpeasRichContent) return load(base + 'silverpeas-rich-content.js');
    })
        .then(null, function() {});
  }-*/;

  private static native Node render(String text) /*-{
    return $wnd.SilverpeasMarkdown ? $wnd.SilverpeasMarkdown.render(text) : null;
  }-*/;

  MessageBody(String text, MessagesPage page) {
    this.msg = page.msg;
    this.page = page;
    meetingInvitation = text.startsWith("📹 [");
    contributionAnnouncement = text.startsWith("📅 ") || text.startsWith("💡 ");
    quoteStart = RegExp.compile("^\\s*>\\s*\\[").test(text);
    setStyleName("discussion-text");
    Node fragment = render(text);
    if (fragment == null) {
      appendLinks(text.replaceAll("@\\[([^\\]]+)\\]\\([0-9]+\\)", "@$1"));
    } else {
      addStyleName("discussion-markdown");
      adaptLinks(fragment);
      getElement().appendChild(fragment);
    }
  }

  private void adaptLinks(Node parent) {
    Node next;
    for (Node node = parent.getFirstChild(); node != null; node = next) {
      next = node.getNextSibling();
      if (node.getNodeType() == Node.TEXT_NODE) {
        if (!node.getNodeValue().contains("://") && !node.getNodeValue().contains("/silverpeas/")) continue;
        placeholder = node;
        appendLinks(node.getNodeValue());
        parent.removeChild(node);
        placeholder = null;
      } else if (node.getNodeType() == Node.ELEMENT_NODE) {
        Element element = node.cast();
        String tag = element.getTagName();
        if (element.hasAttribute("data-sp-mention")) {
          String id = element.getAttribute("data-sp-mention");
          Anchor mention = new Anchor(element.getInnerText(), "#");
          mention.setStyleName("discussion-mention");
          if (SpMobil.getUser() != null && id.equals(SpMobil.getUser().getId())) {
            mention.addStyleName("discussion-mention-me");
          }
          mention.addClickHandler(event -> {
            event.preventDefault();
            page.openProfile(id);
          });
          placeholder = node;
          appendAnchor(mention);
          parent.removeChild(node);
          placeholder = null;
        } else if ("A".equalsIgnoreCase(tag)) {
          String href = element.getAttribute("href");
          String label = element.getInnerText();
          placeholder = node;
          addUrl(href, href.equals(label) ? null : label, label);
          parent.removeChild(node);
          placeholder = null;
        } else if (!"CODE".equalsIgnoreCase(tag) && !"PRE".equalsIgnoreCase(tag)) {
          adaptLinks(node);
        }
      }
    }
  }

  private void appendLinks(String text) {
    String target = "(?:https?://|/silverpeas/(?:Contribution|Rdiscussion|RpollingStation)/)";
    RegExp links = RegExp.compile(
        "\\[([^\\]\\r\\n]+)\\]\\((" + target + "[^\\s<>]+?)\\)|<(" + target
            + "[^\\s<>]+)>|(" + target + "[^\\s<>\"']+)", "gi");
    int start = 0;
    MatchResult match;
    while ((match = links.exec(text)) != null) {
      appendText(text.substring(start, match.getIndex()));
      String href = match.getGroup(2);
      if (href == null) href = match.getGroup(3);
      if (href == null) href = trimPunctuation(match.getGroup(4));
      start = match.getIndex() + (match.getGroup(4) == null ? match.getGroup(0).length() : href.length());
      addUrl(href, match.getGroup(1), text.substring(match.getIndex(), start));
    }
    appendText(text.substring(start));
  }

  private static boolean isInstanceOrigin(String origin) {
    return origin.equals(ResourcesManager.getParam("localServerUrl"))
        || origin.equals(ResourcesManager.getParam("serverUrl"));
  }

  static URL resolveUrl(String href) {
    URL url = new URL(href, DomGlobal.location.origin);
    // Only remap local contribution links from this instance.
    if (url.username.isEmpty() && url.password.isEmpty()
        && isInstanceOrigin(url.origin) && !url.origin.equals(DomGlobal.location.origin)
        && url.pathname.matches("/silverpeas/(visio|Contribution|Publication|Rdiscussion|"
            + "RpollingStation|Rkmelia|Rtoolbox|Rkmax)/.+")) {
      url = new URL(url.pathname + url.search + url.hash, DomGlobal.location.origin);
    }
    return url;
  }

  private void addUrl(String href, String title, String fallback) {
    URL url;
    try {
      url = resolveUrl(href);
    } catch (RuntimeException invalidUrl) {
      appendText(fallback);
      return;
    }
    if (!("http:".equals(url.protocol) || "https:".equals(url.protocol))
        || !url.username.isEmpty() || !url.password.isEmpty()) {
      appendText(fallback);
      return;
    }
    if (quoteStart) {
      quoteStart = false;
      // Resolve an old quote by its message id in the current instance, regardless of
      // the address used to compose it. The channel REST service checks access.
      if (title != null) {
        MatchResult quote = RegExp.compile(
            "^/silverpeas/Rdiscussion/(discussion[0-9]+)/(?:channels/([a-zA-Z0-9-]+)/)?messages/([a-zA-Z0-9-]+)$")
            .exec(url.pathname);
        if (quote != null && page.instance.equals(quote.getGroup(1))) {
          mobileLink(title, () -> page.openQuotedAuthor(quote.getGroup(2), quote.getGroup(3)));
          return;
        }
      }
    }
    if (!channelLink(url, title)) {
      appendLink(url, title);
    }
  }

  private void appendText(String value) {
    if (value.isEmpty()) return;
    Node text = Document.get().createTextNode(value);
    if (placeholder == null) getElement().appendChild(text);
    else placeholder.getParentNode().insertBefore(text, placeholder);
  }

  private void appendAnchor(Anchor link) {
    add(link);
    if (placeholder != null) placeholder.getParentNode().insertBefore(link.getElement(), placeholder);
  }

  private static String trimPunctuation(String value) {
    String result = value.replaceAll("[.,;:!?…]+$", "");
    if (result.endsWith(")") && !result.contains("(")) {
      result = result.substring(0, result.length() - 1);
    }
    return result;
  }

  private boolean channelLink(URL url, String title) {
    if (!url.origin.equals(DomGlobal.location.origin)) return false;
    MatchResult channel = RegExp.compile(
        "^/silverpeas/Rdiscussion/(discussion[0-9]+)/(?:channels/(main|[a-fA-F0-9-]{36})/)?Main/?$")
        .exec(url.pathname);
    if (channel == null) return false;
    String key = channel.getGroup(2) == null ? "main" : channel.getGroup(2);
    mobileLink(title == null ? msg.channels() : title, () -> page.openChannel(channel.getGroup(1), key));
    return true;
  }

  private void appendLink(URL url, String title) {
    String path = url.pathname;
    if (!url.origin.equals(DomGlobal.location.origin)) {
      // Legacy announcements can carry an obsolete address. Only resolve known
      // contribution identifiers, never treat the old host as a trusted origin.
      if (contributionAnnouncement && title == null && contributionLink(path, null)) return;
      if (meetingInvitation && path.matches("/silverpeas/visio/discussion-"
          + "[a-fA-F0-9]{8}(-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}")) {
        externalLink(new URL(path, DomGlobal.location.origin), title == null ? msg.visio() : title);
        return;
      }
      externalLink(url, title == null ? url.host : title + " (" + url.host + ")");
      return;
    }
    if (path.startsWith("/silverpeas/visio/")) {
      externalLink(url, title == null ? msg.visio() : title);
      return;
    }
    String publicationId = null;
    if (path.matches("/silverpeas/Publication/[0-9]+")) {
      publicationId = path.substring(path.lastIndexOf('/') + 1);
    } else if (path.matches("/silverpeas/R(kmelia|toolbox|kmax)/[^/]+/(ViewPublication|searchResult)")) {
      publicationId = url.searchParams.get("PubId");
      if (publicationId == null && "Publication".equals(url.searchParams.get("Type"))) {
        publicationId = url.searchParams.get("Id");
      }
    }
    if (publicationId != null && publicationId.matches("[0-9]+")) {
      String permalink = "/silverpeas/Publication/" + publicationId;
      mobileLink(title == null ? msg.viewPublication() : title,
          () -> LinksManager.navigateToPermalink(permalink));
      return;
    }
    MatchResult vote = RegExp.compile("^/silverpeas/RpollingStation/(pollingStation[0-9]+)/searchResult/?$").exec(path);
    if (vote != null && "QuestionContainer".equals(url.searchParams.get("Type"))) {
      String voteId = url.searchParams.get("Id");
      String label = title == null ? msg.viewVote() : title;
      if (voteId != null && voteId.matches("[0-9]+")) {
        mobileLink(label, () -> ShortCutRouter.route(SpMobil.getUser(), vote.getGroup(1),
            ContentsTypes.QuestionContainer.name(), voteId, null, null));
      } else {
        appendText(label);
      }
      return;
    }
    if (contributionLink(path, title)) return;
    externalLink(url, title == null
        ? (path.startsWith("/silverpeas/Contribution/") ? msg.viewContribution() : msg.openLink())
        : title);
  }

  private boolean contributionLink(String path, String title) {
    String prefix = "/silverpeas/Contribution/";
    if (path.startsWith(prefix)) {
      try {
        String encoded = com.google.gwt.http.client.URL.decodePathSegment(path.substring(prefix.length()));
        String id = DomGlobal.atob(encoded);
        if (id.matches("suggestionBox[0-9]+:Suggestion:[a-zA-Z0-9-]+")) {
          mobileLink(title == null ? msg.viewIdea() : title,
              () -> ShortCutRouter.route(SpMobil.getUser(), id.substring(0, id.indexOf(':')),
                  "Suggestion", id.substring(id.lastIndexOf(':') + 1), null, null));
          return true;
        }
        if (id.matches("almanach[0-9]+:CalendarEvent:[a-zA-Z0-9-]+")) {
          mobileLink(title == null ? msg.viewEvent() : title,
              () -> ShortCutRouter.route(SpMobil.getUser(), id.substring(0, id.indexOf(':')),
                  ContentsTypes.Event.name(), null, encoded, null));
          return true;
        }
      } catch (RuntimeException ignored) {
        // Other contribution formats still have a usable permalink.
      }
    }
    return false;
  }

  private void mobileLink(String label, Runnable navigate) {
    Anchor link = new Anchor(label, "#");
    link.addClickHandler(event -> {
      event.preventDefault();
      navigate.run();
    });
    appendAnchor(link);
  }

  private void externalLink(URL url, String label) {
    Anchor link = new Anchor(label, url.href, "_blank");
    link.getElement().setAttribute("rel", "noopener noreferrer");
    if (!url.origin.equals(DomGlobal.location.origin)) link.setTitle(url.href);
    appendAnchor(link);
  }
}
