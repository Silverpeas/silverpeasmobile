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

package org.silverpeas.mobile.client.common;

import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.dom.client.IFrameElement;
import com.google.gwt.http.client.*;
import com.google.gwt.user.client.Window;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.common.event.ErrorEvent;
import org.silverpeas.mobile.client.common.navigation.UrlUtils;
import org.silverpeas.mobile.client.components.IframePage;

/**
 * @author svu
 */
public class PublicationContentHelper {

  public static void showContent(String pubId, String appId, String title) {

    // compute height available for content
    int heightAvailable = Window.getClientHeight() -
        (SpMobil.getMainPage().getHeaderHeight() + SpMobil.getMainPage().getFooterHeight());
    int widthAvailable = Window.getClientWidth();
    // display content
    final String url = UrlUtils.getServicesLocation() + "PublicationContent" + "?id=" + pubId + "&componentId=" + appId + "&width=" + widthAvailable;

    try {
      new RequestBuilder(RequestBuilder.GET, url).sendRequest(null, new RequestCallback() {
        @Override
        public void onResponseReceived(final Request request, final Response response) {
          IframePage page = new IframePage("javascript:;", response.getText());
          page.setSize(widthAvailable + "px", heightAvailable + "px");
          page.setPageTitle(title);
          page.show();
        }

        @Override
        public void onError(final Request request, final Throwable throwable) {
          EventBus.getInstance().fireEvent(new ErrorEvent(throwable));
        }
      });

    } catch (RequestException e) {
      EventBus.getInstance().fireEvent(new ErrorEvent(e));
    }
  }

  public static void showContent(String pubId, String appId, Element basement) {
    int widthAvailable = Window.getClientWidth();
    final String url = UrlUtils.getServicesLocation() + "PublicationContent" + "?id=" + pubId + "&componentId=" + appId + "&width=" + widthAvailable;
    String zoom = SpMobil.getContentZoomLevel();
    IFrameElement iframeC = Document.get().createIFrameElement();
    iframeC.setId("htmlContent");
    iframeC.setAttribute("scrolling", "no");
    iframeC.setSrc(url);

    fitEmbeddedContent(iframeC, zoom);
    String s = "border-style: none; width: 100%; overflow: hidden;";
    iframeC.setAttribute("style", s);
    basement.appendChild(iframeC);
  }

  private static native void fitEmbeddedContent(IFrameElement frame, String zoom) /*-{
    frame.onload = $entry(function() {
      var doc = frame.contentDocument;
      if (!doc || !doc.body) return;
      doc.body.style.zoom = zoom;
      var content = doc.querySelector('#real-element.sp-wysiwyg');
      if (!content) {
        frame.style.height = doc.body.scrollHeight + 'px';
        return;
      }
      // Measure the content, not the frame viewport, so it can also shrink.
      function fit() {
        var height = Math.ceil(content.getBoundingClientRect().bottom);
        if (height > 0) frame.style.height = height + 'px';
      }
      fit();
      var view = frame.contentWindow;
      if (view.ResizeObserver) {
        var observer = new view.ResizeObserver(fit);
        observer.observe(content);
        view.addEventListener('pagehide', function() { observer.disconnect(); }, {once: true});
      } else {
        view.addEventListener('resize', fit);
      }
    });
  }-*/;
}
