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

package org.silverpeas.mobile.client.apps.documents.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.core.client.JavaScriptObject;
import org.silverpeas.mobile.client.apps.documents.resources.DocumentsMessages;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.shared.dto.documents.SimpleDocumentDTO;

/** Shares a downloaded copy, independently of Silverpeas sharing tickets. */
public final class NativeFileShare {
  private static final DocumentsMessages msg = GWT.create(DocumentsMessages.class);
  private static final ApplicationMessages global = GWT.create(ApplicationMessages.class);
  private final org.silverpeas.mobile.client.components.base.PageContent page;
  private final String name, type;
  private final boolean allowed;
  private final String url;
  private boolean pending;

  NativeFileShare(FilePage page, SimpleDocumentDTO file, String url) {
    this(page, file.getFileName(), file.getContentType(), url, file.isDownloadable());
  }

  public NativeFileShare(org.silverpeas.mobile.client.components.base.PageContent page,
      String name, String type, String url, boolean allowed) {
    this.page = page;
    this.name = name;
    this.type = type;
    this.allowed = allowed;
    this.url = url;
  }

  public static native boolean supports(String name, String type) /*-{
    try {
      var nav = $wnd.navigator;
      return !!(nav.share && nav.canShare &&
          nav.canShare({files: [new $wnd.File(["x"], name, {type: type})]}));
    } catch (e) {
      return false;
    }
  }-*/;

  public void start() {
    if (pending || !page.isVisible() || !allowed) return;
    pending = true;
    fetchFile(url, name, type);
  }

  private void ready(JavaScriptObject copy) {
    pending = false;
    if (page.isVisible()) share(copy, true);
  }

  private void failed() {
    pending = false;
    if (page.isVisible()) Snackbar.show(msg.shareFileFailed(), Snackbar.DELAY, Snackbar.ERROR);
  }

  // A slow download can outlive the browser's transient user activation.
  private void confirm(JavaScriptObject copy) {
    if (!page.isVisible()) return;
    Snackbar.showStackedConfirmation(msg.shareFileReady(), msg.share(), global.cancelBtnLabel(),
        () -> {
          if (page.isVisible()) share(copy, false);
        }, null);
  }

  private native void fetchFile(String url, String name, String type) /*-{
    var self = this;
    $wnd.fetch(url, {mode: "same-origin", credentials: "same-origin", redirect: "error", cache: "no-store"})
      .then(function(response) {
        // Reject login pages and error responses even if returned with a successful status.
        if (response.status !== 200 || !/^attachment\b/i.test(response.headers.get("Content-Disposition") || "")) {
          throw new Error("Missing attachment");
        }
        return response.blob();
      }).then($entry(function(blob) {
        var copy = new $wnd.File([blob], name, {type: type || blob.type});
        if (!$wnd.navigator.canShare({files: [copy]})) {
          self.@org.silverpeas.mobile.client.apps.documents.pages.NativeFileShare::failed()();
          return;
        }
        self.@org.silverpeas.mobile.client.apps.documents.pages.NativeFileShare::ready(Lcom/google/gwt/core/client/JavaScriptObject;)(copy);
      }))["catch"]($entry(function() {
        self.@org.silverpeas.mobile.client.apps.documents.pages.NativeFileShare::failed()();
      }));
  }-*/;

  private native void share(JavaScriptObject copy, boolean retry) /*-{
    var self = this;
    var error = $entry(function(e) {
      if (e.name === "AbortError") return;
      if (retry && e.name === "NotAllowedError") {
        self.@org.silverpeas.mobile.client.apps.documents.pages.NativeFileShare::confirm(Lcom/google/gwt/core/client/JavaScriptObject;)(copy);
      } else {
        self.@org.silverpeas.mobile.client.apps.documents.pages.NativeFileShare::failed()();
      }
    });
    try {
      $wnd.navigator.share({files: [copy]})["catch"](error);
    } catch (e) {
      error(e);
    }
  }-*/;
}
