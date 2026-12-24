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
import com.google.gwt.core.client.JavaScriptObject;
import elemental2.dom.HTMLTextAreaElement;
import jsinterop.base.Js;
import com.google.gwt.regexp.shared.MatchResult;
import com.google.gwt.regexp.shared.RegExp;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.TextArea;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Participant;

import java.util.List;

/** Keep the visible names separate from the identifiers sent to Discussion. */
final class MentionPicker {
  private final RegExp trigger = RegExp.compile("(?:^|\\s)@([^\\s@\\[\\]]*)$");
  private final FlowPanel list = new FlowPanel();
  private final TextArea field;
  private final MessagesPage page;
  private final String channel;
  private JavaScriptObject state;
  private Participant[] people;
  private boolean pending;
  private int generation;

  MentionPicker(MessagesPage page, String channel, FlowPanel container, TextArea field) {
    this.page = page;
    this.channel = channel;
    this.field = field;
    list.setStyleName("discussion-mentions");
    container.add(list);
    reset("");
    HTMLTextAreaElement area = Js.uncheckedCast(field.getElement());
    area.addEventListener("input", event -> {
      sync(state, field.getText());
      update();
    });
    field.addClickHandler(event -> update());
    field.addKeyUpHandler(event -> {
      int key = event.getNativeKeyCode();
      if (key == KeyCodes.KEY_ESCAPE) dismiss();
      else if (key >= KeyCodes.KEY_END && key <= KeyCodes.KEY_DOWN) update();
    });
    field.addBlurHandler(event -> dismiss());
  }

  void reset(String text) {
    dismiss();
    state = decode(text);
    field.setText(state == null ? text : plain(state));
  }

  void dismiss() {
    generation++;
    people = null;
    pending = false;
    list.clear();
    list.setVisible(false);
  }

  private void update() {
    int caret = field.getCursorPos();
    MatchResult match = trigger.exec(field.getText().substring(0, caret));
    if (match == null || field.getSelectionLength() != 0 || !available()) {
      dismiss();
      return;
    }
    if (state == null) state = decode(field.getText());
    if (pending) return;
    if (people == null) {
      pending = true;
      int current = generation;
      page.<List<Participant>>call(cb -> page.service.mentions(page.instance, channel, cb), result -> {
        people = result.toArray(new Participant[0]);
        update();
      }, () -> pending = false, true, () -> current == generation);
      return;
    }
    String query = match.getGroup(1);
    list.clear();
    for (Participant person : filter(people, query)) {
      Button option = new Button();
      option.setText(person.name);
      option.getElement().insertFirst(ChannelResourcesPage.avatar(person.avatar).getElement());
      option.addMouseDownHandler(event -> event.preventDefault());
      option.addClickHandler(event -> insert(person, caret - query.length() - 1, caret));
      list.add(option);
    }
    list.setVisible(list.getWidgetCount() > 0);
    list.getElement().setScrollTop(0);
  }

  private void insert(Participant person, int start, int end) {
    String value = field.getText();
    String name = person.name.replace(']', ' ').replace('[', ' ');
    String text = value.substring(0, start) + "@" + name + " " + value.substring(end);
    sync(state, text);
    remember(state, start, name, person.id);
    field.setText(text);
    field.setFocus(true);
    field.setCursorPos(start + name.length() + 2);
    dismiss();
  }

  String encoded() {
    String value = field.getText();
    sync(state, value);
    return state == null ? value : encode(state);
  }

  // Reuse the desktop editor's range tracking, including edits before a mention.
  private static native boolean available() /*-{
    return !!$wnd.SilverpeasRichContent;
  }-*/;

  private static native JavaScriptObject decode(String value) /*-{
    return $wnd.SilverpeasRichContent ? $wnd.SilverpeasRichContent.decodeMentions(value) : null;
  }-*/;

  private static native String plain(JavaScriptObject state) /*-{
    return state.text;
  }-*/;

  private static native void sync(JavaScriptObject state, String value) /*-{
    if (!state || state.text === value) return;
    state.mentions = $wnd.SilverpeasRichContent.moveMentions(state.text, value, state.mentions);
    state.text = value;
  }-*/;

  private static native void remember(JavaScriptObject state, int start, String name, String id) /*-{
    state.mentions.push({start:start, end:start + name.length + 1, name:name, id:id});
  }-*/;

  private static native String encode(JavaScriptObject state) /*-{
    return $wnd.SilverpeasRichContent.encodeMentions(state.text, state.mentions);
  }-*/;

  private static native Participant[] filter(Participant[] people, String query) /*-{
    return $wnd.SilverpeasRichContent.filterPeople(people, query);
  }-*/;
}
