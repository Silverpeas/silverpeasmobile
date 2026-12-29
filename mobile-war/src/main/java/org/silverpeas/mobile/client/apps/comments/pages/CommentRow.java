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

package org.silverpeas.mobile.client.apps.comments.pages;

import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.regexp.shared.MatchResult;
import com.google.gwt.regexp.shared.RegExp;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.components.LongPressSelection;
import org.silverpeas.mobile.shared.dto.comments.CommentDTO;
import static org.silverpeas.mobile.client.apps.comments.pages.CommentsPage.*;

final class CommentRow extends FocusPanel {
  CommentRow(CommentsPage page, CommentDTO dto, String query, int limit) {
    setStyleName("cm-row");
    String name = author(dto);
    getElement().setAttribute("aria-label", msg.actions() + " · " + name);
    FlowPanel line = panel("cm-line");
    setWidget(line);
    Button avatar = button("", () -> {});
    avatar.setStyleName("cm-avatar");
    avatar.getElement().setAttribute("aria-label", msg.profile() + " · " + name);
    avatar.addClickHandler(e -> {
      e.stopPropagation();
      if (page.isSelectionMode()) page.select(dto, this);
      else page.profile(dto);
    });
    String[] words = name.trim().split(" +");
    String initials = name.isEmpty() ? "?" : name.substring(0, 1);
    if (words.length > 1) initials += words[words.length - 1].substring(0, 1);
    avatar.setText(initials.toUpperCase());
    if (dto.getAuthor() != null && present(dto.getAuthor().getAvatar())) {
      Image image = new Image();
      image.setAltText("");
      image.addErrorHandler(e -> image.setVisible(false));
      image.setUrl(dto.getAuthor().getAvatar());
      FlowPanel portrait = panel("cm-portrait");
      portrait.add(avatar);
      portrait.add(image);
      line.add(portrait);
    } else line.add(avatar);
    FlowPanel info = panel("cm-info");
    line.add(info);
    Label by = label("", "cm-author");
    highlight(by.getElement(), name, query);
    info.add(by);
    Label text = label("", "cm-text");
    info.add(text);
    String message = safe(dto.getText());
    boolean shorten = message.length() > limit && query.isEmpty();
    if (shorten && Character.isHighSurrogate(message.charAt(limit - 1))) limit--;
    String preview = shorten ? message.substring(0, limit) + "…" : message;
    write(text.getElement(), preview, query);
    if (shorten) {
      Button more = new Button();
      more.setText(msg.more());
      more.setStyleName("cm-more");
      more.addClickHandler(e -> {
        e.stopPropagation();
        boolean expand = more.getText().equals(msg.more());
        write(text.getElement(), expand ? message : preview, query);
        more.setText(expand ? msg.less() : msg.more());
      });
      info.add(more);
    }
    if (present(dto.getModificationDate()) && !dto.getModificationDate().equals(dto.getCreationDate()))
      info.add(label(msg.edited() + " · " + dto.getModificationDate(), "cm-muted"));
    text.addClickHandler(e -> {
      if (Element.as(e.getNativeEvent().getEventTarget()).getParentElement().getTagName().equalsIgnoreCase("a")
          || Element.as(e.getNativeEvent().getEventTarget()).getTagName().equalsIgnoreCase("a"))
        e.stopPropagation();
    });
    LongPressSelection.bind(this, page, () -> true, () -> page.select(dto, this),
        () -> page.select(dto, this));
  }

  static String author(CommentDTO dto) {
    return dto.getAuthor() == null || !present(dto.getAuthor().getFullName())
        ? msg.unknown() : dto.getAuthor().getFullName();
  }

  // Never interpret user content as HTML.
  private static void write(Element parent, String value, String query) {
    parent.removeAllChildren();
    RegExp urls = RegExp.compile("https?://[^\\s<>\"']+", "gi");
    MatchResult match;
    int start = 0;
    while ((match = urls.exec(value)) != null) {
      highlight(parent, value.substring(start, match.getIndex()), query);
      String url = match.getGroup(0);
      Element link = Document.get().createAnchorElement();
      link.setAttribute("href", url);
      link.setAttribute("target", "_blank");
      link.setAttribute("rel", "noopener noreferrer");
      highlight(link, url, query);
      parent.appendChild(link);
      start = match.getIndex() + url.length();
    }
    highlight(parent, value.substring(start), query);
  }

  private static void highlight(Element parent, String text, String query) {
    String lower = text.toLowerCase();
    int start = 0;
    int index;
    while (!query.isEmpty() && (index = lower.indexOf(query, start)) >= 0) {
      parent.appendChild(Document.get().createTextNode(text.substring(start, index)));
      Element mark = Document.get().createElement("mark");
      start = index + query.length();
      mark.setInnerText(text.substring(index, start));
      parent.appendChild(mark);
    }
    parent.appendChild(Document.get().createTextNode(text.substring(start)));
  }
}
