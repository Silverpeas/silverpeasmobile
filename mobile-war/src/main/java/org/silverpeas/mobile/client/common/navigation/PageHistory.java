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

package org.silverpeas.mobile.client.common.navigation;

import org.silverpeas.mobile.client.common.network.FileTransferManager;
import com.google.gwt.event.logical.shared.ValueChangeEvent;
import com.google.gwt.event.logical.shared.ValueChangeHandler;
import com.google.gwt.user.client.History;
import com.google.gwt.user.client.Window;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.components.base.PageContent;

import java.util.EmptyStackException;
import java.util.Iterator;
import java.util.Stack;

public class PageHistory implements ValueChangeHandler<String> {

  private static PageHistory instance = null;
  private boolean noHistoryEvent = false;

  private Stack<PageContent> pages = new Stack<PageContent>();
  private String firstToken = "";

  public static PageHistory getInstance() {
    if (instance == null) {
      instance = new PageHistory();
      History.addValueChangeHandler(instance);
    }
    return instance;
  }

  public void gotoToFullScreen(String token) {
    hideCallback();
    pages.push(null);
    browserGoto(""+token);
  }

  public void goTo(PageContent page) {
    hideCallback();
    if (pages.isEmpty()) firstToken = "" + page.hashCode();
    pages.push(page);
    SpMobil.getMainPage().setContent(page, true);
    page.setVisible(true);
    Window.scrollTo(0,0);
    browserGoto(""+page.hashCode());
  }

  public void replaceCurrent(PageContent page) {
    hideCallback();
    pages.pop().stop();
    pages.push(page);
    SpMobil.getMainPage().setContent(page, true);
    page.setVisible(true);
    Window.scrollTo(0, 0);
    History.replaceItem(String.valueOf(page.hashCode()), false);
  }

  private void hideCallback() {
    PageContent currentPage = null;
    try { currentPage = pages.peek(); } catch (EmptyStackException e) {}
    if (currentPage != null) currentPage.hide();
  }

  public PageContent back() {
    if (!pages.isEmpty() && getCurrent() != null && (FileTransferManager.busy() || !getCurrent().canLeave())) return null;
    String url = Window.Location.getHref();
    String query = Window.Location.getQueryString();
    if (url.contains("?") && pages.size() == 2) {
      // first page is empty app, because open with shortcut (ex : notification)
      Window.Location.assign(url.replace(query, ""));
      return null;
    } else {
      hideCallback();
      PageContent page = pages.pop();
      page.stop();
      page = pages.peek();
      SpMobil.getMainPage().setContent(page, false);
      page.setVisible(true);
      browserBack();
      return page;
    }
  }

  public PageContent getCurrent() {
    return pages.peek();
  }

  public int size() {
    return pages.size();
  }

  public void goBackToFirst() {
    hideCallback();
    while(!pages.isEmpty()) {
      PageContent currentPage = pages.pop();
      if (pages.isEmpty()) {
        pages.push(currentPage);
        SpMobil.getMainPage().setContent(currentPage, false);
        browserGoto(""+currentPage.hashCode());
        break;
      } else {
        currentPage.stop();
      }
    }
  }

  public void clear() {
    while(!pages.isEmpty()) {
      PageContent currentPage = pages.pop();
      currentPage.stop();
    }
  }

  public boolean isVisible(PageContent page) {
    PageContent currentPage = pages.peek();
    return (currentPage == page);
  }

  private void back(String token) {
    if (!pages.isEmpty() && getCurrent() != null && (FileTransferManager.busy() || !getCurrent().canLeave())) {
      browserGoto(String.valueOf(getCurrent().hashCode()));
      return;
    }
    String url = Window.Location.getHref();
    String query = Window.Location.getQueryString();
    if (url.contains("?")) {
      Window.Location.assign(url.replace(query, ""));
    } else {
      boolean back = false;
      if (token.isEmpty()) {
        // prevent exit
        browserGoto(firstToken);
      } else {
        back = isBackAction(token);
        if (back) {
          PageContent page = pages.pop();
          if (page != null) {
            page.stop();
            page = pages.peek();
            SpMobil.getMainPage().setContent(page, false);
            page.setVisible(true);
          } else {
            SpMobil.restoreMainPage();
          }
        }
      }
    }
  }

  private boolean isBackAction(String token) {
    if (!pages.isEmpty()) {
      if (pages.peek()==null) return true;
      if (String.valueOf(pages.peek().hashCode()).equals(token)) {
        return false;
      } else {
        Iterator<PageContent> iPages = pages.iterator();
        while (iPages.hasNext()) {
          PageContent page = (PageContent) iPages.next();
          if (String.valueOf(page.hashCode()).equals(token)) {
            return true;
          }
        }
      }
    }
    return false;
  }

  private void browserBack() {
    noHistoryEvent = true;
    History.back();
  }

  private void browserGoto(String token) {
    noHistoryEvent = true;
    History.newItem(token);
  }

  @Override
  public void onValueChange(ValueChangeEvent<String> event) {
    if (!noHistoryEvent) {
      back(event.getValue());
    }
    noHistoryEvent = false;
  }
}
