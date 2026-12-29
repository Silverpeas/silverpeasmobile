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

package org.silverpeas.mobile.client.components;

import com.google.gwt.core.client.GWT;
import com.google.gwt.event.dom.client.*;
import com.google.gwt.user.client.Timer;
import com.google.gwt.user.client.ui.FocusPanel;
import com.google.gwt.user.client.ui.Widget;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.base.PageContent;

/** Starts a selection without also activating the item on release. */
public final class LongPressSelection {
  public interface Permission {
    boolean allowed();
  }

  private final Widget row;
  private final PageContent page;
  private final Permission permission;
  private final Runnable select;
  private boolean held;
  private final Timer press = new Timer() {
    @Override public void run() {
      if (canStart()) {
        held = true;
        select.run();
      }
    }
  };

  public static void bind(Widget row, PageContent page, Permission permission,
      Runnable select, Runnable activate) {
    new LongPressSelection(row, page, permission, select, activate);
  }

  private LongPressSelection(Widget row, PageContent page, Permission permission,
      Runnable select, Runnable activate) {
    this.row = row;
    this.page = page;
    this.permission = permission;
    this.select = select;
    row.addDomHandler(e -> e.preventDefault(), ContextMenuEvent.getType());
    row.addDomHandler(e -> {
      press.cancel();
      held = false;
      if (e.getTouches().length() == 1 && canStart()) press.schedule(delay());
    }, TouchStartEvent.getType());
    row.addDomHandler(e -> press.cancel(), TouchMoveEvent.getType());
    row.addDomHandler(e -> press.cancel(), TouchCancelEvent.getType());
    row.addDomHandler(e -> {
      press.cancel();
      if (held) e.preventDefault();
    }, TouchEndEvent.getType());
    row.addAttachHandler(e -> {
      if (!e.isAttached()) press.cancel();
    });
    row.addDomHandler(e -> held = false, MouseDownEvent.getType());
    row.addDomHandler(e -> {
      if (!held) activate.run();
      held = false;
    }, ClickEvent.getType());
    // Native buttons already synthesize a click for Enter and Space.
    if (row instanceof FocusPanel) {
      row.addDomHandler(e -> {
        if (e.getNativeKeyCode() == KeyCodes.KEY_ENTER || e.getNativeKeyCode() == KeyCodes.KEY_SPACE) {
          e.preventDefault();
          activate.run();
        }
      }, KeyDownEvent.getType());
    }
  }

  private boolean canStart() {
    return row.isAttached() && page.isVisible() && !page.isSelectionMode() && permission.allowed();
  }

  private static int delay() {
    SelectionDefaults defaults = GWT.create(SelectionDefaults.class);
    return SelectionDelay.parse(ResourcesManager.getParam("selection.delay"), defaults.delay());
  }
}
