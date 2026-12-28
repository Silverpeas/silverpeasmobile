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

package org.silverpeas.mobile.client.apps.config.pages;

import com.google.gwt.dom.client.Element;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.HTML;
import com.google.gwt.user.client.ui.Label;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.config.resources.ConfigMessages;
import org.silverpeas.mobile.client.components.base.NavigationPreferences;

import java.util.List;

final class NavigationEditor {
  private final FlowPanel panel;
  private final ConfigMessages msg;
  private final NavigationPreferences nav = SpMobil.getMainPage().getNavigation();
  private String selected;
  private boolean destination;
  private boolean saved = true;

  NavigationEditor(FlowPanel panel, ConfigMessages msg) {
    this.panel = panel;
    this.msg = msg;
    render();
  }

  private Label label(String text, String style) {
    Label l = new Label(text);
    l.setStyleName(style);
    return l;
  }

  private void render() {
    panel.clear();
    List<String> bar = nav.order(true);
    heading(msg.navBar(), bar.size() + " / " + nav.max);
    if (!saved) panel.add(label(msg.navError(), "cfg-note"));
    if (selected == null) {
      panel.add(label(msg.navHint(), "cfg-note"));
    } else {
      String name = nav.item(selected).label;
      panel.add(label(destination && !bar.contains(selected) ? msg.navSwap(name) : msg.navMove(name), "cfg-note"));
      panel.add(button("nav-cancel", msg.navCancel(), () -> finish(true)));
    }
    rows(bar, true);
    heading(msg.navSide(), "");
    rows(nav.order(false), false);
    if (selected == null) panel.add(button("nav-reset", msg.navReset(), () -> finish(nav.reset())));
  }

  private void heading(String title, String count) {
    FlowPanel h = new FlowPanel();
    h.setStyleName("cfg-heading nav-heading");
    h.getElement().setAttribute("role", "heading");
    h.add(new Label(title));
    h.add(new Label(count));
    panel.add(h);
  }

  private Button button(String style, String label, Runnable action) {
    Button b = new Button();
    b.setStyleName(style);
    b.setText(label);
    b.getElement().setAttribute("type", "button");
    b.addClickHandler(e -> action.run());
    return b;
  }

  private void choose(String id, boolean bar) {
    selected = id;
    destination = bar;
    render();
    panel.getElement().scrollIntoView();
  }

  private void finish(boolean success) {
    selected = null;
    saved = success;
    render();
  }

  private void rows(List<String> ids, boolean bar) {
    boolean full = nav.order(true).size() >= nav.max;
    boolean allFixed = nav.order(true).stream().allMatch(nav::locked);
    for (String id : ids) {
      NavigationPreferences.Item item = nav.item(id);
      FlowPanel row = new FlowPanel();
      row.setStyleName("nav-row");
      row.getElement().setAttribute("data-id", id);
      panel.add(row);
      boolean locked = nav.locked(id);
      boolean pick = selected != null && destination == bar && !locked && !id.equals(selected);
      if (id.equals(selected)) row.addStyleName("nav-selected");
      if (!locked && selected == null) {
        Button grip = button("nav-grip", "", () -> choose(id, bar));
        grip.getElement().setAttribute("aria-label", msg.navOrder() + " " + item.label);
        row.add(grip);
        drag(grip.getElement(), id, nav.dragThreshold);
      } else {
        row.add(label("", "nav-space"));
      }
      HTML icon = new HTML(item.icon);
      icon.setStyleName("nav-icon");
      row.add(icon);
      row.add(label(item.label, "nav-name"));
      if (locked) {
        Label lock = label("", "nav-lock");
        lock.setTitle(msg.navFixed());
        row.add(lock);
      } else if (pick || selected == null) {
        boolean replace = !bar && full;
        Button action = button(pick ? "nav-pick" : bar ? "nav-minus" : "nav-plus", "", () -> {
          if (pick) finish(nav.move(selected, id));
          else if (replace) choose(id, true);
          else finish(nav.move(id, null));
        });
        String title = pick ? msg.navChoose() : bar ? msg.navRemove() : msg.navAdd();
        action.getElement().setAttribute("aria-label", title + " " + item.label);
        action.setEnabled(pick || (bar ? ids.size() > nav.min : !full || !allFixed));
        row.add(action);
      }
    }
  }

  private void drop(String id, String target) {
    if (target != null && !id.equals(target) && !nav.locked(target)) finish(nav.move(id, target));
  }

  private native void drag(Element grip, String id, int threshold) /*-{
    var start, target, row = grip.parentNode;
    function clear() {
      if (target) target.classList.remove("nav-target");
      target = null;
    }
    grip.onpointerdown = function(e) {
      if (!e.isPrimary || e.button !== 0) return;
      start = e.clientY;
      grip.setPointerCapture(e.pointerId);
    };
    grip.onpointermove = function(e) {
      if (start == null || !e.isPrimary || (Math.abs(start-e.clientY) < threshold && !target)) return;
      clear();
      var hit = $doc.elementFromPoint(e.clientX,e.clientY);
      var next = hit && hit.closest(".nav-row");
      if (next && next.parentNode === row.parentNode && next.querySelector(".nav-grip")) {
        target = next;
        next.classList.add("nav-target");
      }
    };
    grip.onpointercancel = function() { clear(); start = null; };
    grip.onpointerup = $entry(function(e) {
      if (start == null || !e.isPrimary) return;
      start = null;
      var to = target && target.getAttribute("data-id");
      clear();
      if (to && to !== id) {
        grip.onclick = function(e) { e.stopPropagation(); };
        thisEditor.@org.silverpeas.mobile.client.apps.config.pages.NavigationEditor::drop(Ljava/lang/String;Ljava/lang/String;)(id,to);
      }
    });
    var thisEditor = this;
  }-*/;
}
