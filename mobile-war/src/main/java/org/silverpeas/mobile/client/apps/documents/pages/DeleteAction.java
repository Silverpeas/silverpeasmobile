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
import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.user.client.ui.HTMLPanel;
import org.silverpeas.mobile.client.apps.documents.resources.DocumentsMessages;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.navigation.PageHistory;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.components.base.ActionItem;
import org.silverpeas.mobile.client.components.base.ActionsMenu;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.resources.ApplicationMessages;

final class DeleteAction extends ActionItem {
  private static final DocumentsMessages msg = GWT.create(DocumentsMessages.class);
  private static final ApplicationMessages global = GWT.create(ApplicationMessages.class);

  DeleteAction(PageContent page, String instance, String id, boolean folder,
      String question, String success) {
    setId("ged-remove");
    HTMLPanel item = new HTMLPanel("li", "");
    Anchor link = new Anchor(msg.deleteItem());
    link.setStyleName("");
    asDestructive();
    link.addClickHandler(event -> {
      ActionsMenu.close(getElement());
      confirm(instance, id, folder, null, question, success, () -> {
        PageHistory history = PageHistory.getInstance();
        if (page.isVisible() && history.size() > 1) {
          PageContent parent = history.back();
          if (parent instanceof GedNavigationPage) ((GedNavigationPage) parent).refreshItems();
        }
      });
    });
    item.add(link);
    initWidget(item);
  }

  static void confirm(String instance, String id, boolean folder, String fileId,
      String question, String success, Command refresh) {
    Snackbar.showStackedConfirmation(question, msg.deleteItem(), global.cancelBtnLabel(), () -> {
      RestCallback<Boolean> callback = new RestCallback<Boolean>() {
        @Override
        public void onFailure(RestMethod method, Throwable cause) {
          Snackbar.show(msg.removeFailed(), Snackbar.DELAY, Snackbar.ERROR);
        }

        @Override
        public void onSuccess(RestMethod method, Boolean removed) {
          // SimpleDocumentResource returns HTTP 204 with no JSON body.
          if (Boolean.TRUE.equals(removed) || (fileId != null && method.getStatusCode() == 204)) {
            refresh.execute();
            Snackbar.show(success, Snackbar.DELAY, Snackbar.INFO);
          } else {
            onFailure(method, null);
          }
        }
      };
      if (fileId != null) {
        ServicesLocator.getRestServiceDocuments().deleteFile(instance, fileId, callback);
      } else {
        ServicesLocator.getServiceDocuments().removeDocument(instance, id, folder, callback);
      }
    }, null);
  }
}
