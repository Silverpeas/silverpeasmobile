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

package org.silverpeas.mobile.client.apps.documents.pages.widgets;

import com.google.gwt.core.client.GWT;
import com.google.gwt.core.client.JavaScriptObject;
import org.silverpeas.mobile.client.components.Snackbar;
import com.google.gwt.dom.client.Element;
import com.google.gwt.dom.client.Style;
import com.google.gwt.event.dom.client.ChangeEvent;
import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.uibinder.client.UiHandler;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.user.client.ui.FileUpload;
import com.google.gwt.user.client.ui.Widget;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.documents.events.app.DocumentsLoadGedItemsEvent;
import org.silverpeas.mobile.client.apps.documents.events.app.DocumentsLoadPublicationEvent;
import org.silverpeas.mobile.client.apps.documents.resources.DocumentsDefaults;
import org.silverpeas.mobile.client.apps.documents.resources.DocumentsMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.Notification;
import org.silverpeas.mobile.client.common.navigation.UrlUtils;
import org.silverpeas.mobile.client.common.network.NetworkHelper;
import org.silverpeas.mobile.client.components.base.ActionItem;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.shared.dto.ContentDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;


/**
 * @author: svu
 */
public class AddFileButton extends ActionItem {
    interface AddFileButtonUiBinder extends UiBinder<Widget, AddFileButton> {
    }

    @UiField FileUpload file;
    @UiField Anchor link;
    @UiField(provided = true) protected DocumentsMessages msg = null;


    private String instanceIdValue, locationIdValue;
    private boolean locationIsPublication = false;
    private ApplicationMessages globalMsg = GWT.create(ApplicationMessages.class);

    private static AddFileButtonUiBinder uiBinder = GWT.create(AddFileButtonUiBinder.class);

    public AddFileButton() {
        msg = GWT.create(DocumentsMessages.class);
        initWidget(uiBinder.createAndBindUi(this));
        file.getElement().setAttribute("accept", "*/*");
        file.getElement().setAttribute("multiple", "multiple");
        file.getElement().setAttribute("length", "40");
        file.getElement().getStyle().setDisplay(Style.Display.NONE);
    }

    public void init(String instanceId, String locationId, boolean locationIsPublication) {
        this.instanceIdValue = instanceId;
        this.locationIdValue = locationId;
        this.locationIsPublication = locationIsPublication;
    }

    @UiHandler("file")
    void upload(ChangeEvent event) {
      DocumentsDefaults defaults = GWT.create(DocumentsDefaults.class);
      String url = UrlUtils.getUploadLocation();
      url +=  "FileAction";
      upload(this, file.getElement(), instanceIdValue, locationIdValue, locationIsPublication, url, SpMobil.getUserToken(), defaults.uploadTimeoutMs());
    }

    void scan(JavaScriptObject settings, String language) {
      if (!NetworkHelper.isOnline()) {
        Notification.alert(globalMsg.needToBeOnline());
        return;
      }
      openScanner(settings, language, instanceIdValue, locationIdValue, locationIsPublication,
          UrlUtils.getUploadLocation() + "FileAction", SpMobil.getUserToken(), () -> {
            fileUploadedSuccessfully();
            Snackbar.show(locationIsPublication ? msg.scanSaved() : msg.scanCreated(), Snackbar.DELAY, Snackbar.INFO);
          });
    }

    private static native void openScanner(JavaScriptObject settings, String language,
        String componentId, String locationId, boolean isPublication, String url, String token,
        com.google.gwt.user.client.Command saved) /*-{
      $wnd.openDocumentScanner(settings, language, componentId, locationId, url, token,
          $entry(function() { saved.@com.google.gwt.user.client.Command::execute()(); }), !isPublication);
    }-*/;

    public void fileUploadedSuccessfully() {
        if (locationIsPublication) {
            ContentDTO content = new ContentDTO();
            content.setInstanceId(instanceIdValue);
            content.setType(ContentsTypes.Publication.name());
            content.setContributionId(locationIdValue);
            content.setId(locationIdValue);
            EventBus.getInstance().fireEvent(new DocumentsLoadPublicationEvent(content));
        } else {
            EventBus.getInstance().fireEvent(new DocumentsLoadGedItemsEvent(this.instanceIdValue, this.locationIdValue, true));
        }
    }

    public void fileNotUploaded(int codeError) {
      GWT.log("error " + codeError);
      if (codeError == 413) {
        Notification.alert(msg.maxUploadError());
      } else if (codeError == 415) {
        Notification.alert(msg.fileNotSupportedError());
      } else if (codeError == 403) {
          Notification.alert(msg.fileNotVerifiedError());
      } else if (codeError == 400) {
          Notification.alert(msg.fileInfectedError());
      } else {
          Notification.alert(msg.uploadFailed());
      }
    }

    @UiHandler("link")
    void upload(ClickEvent event) {
        if (NetworkHelper.isOnline()) {
            clickOnInputFile(file.getElement());
        } else {
            Notification.alert(globalMsg.needToBeOnline());
        }
    }

    private static native void upload(AddFileButton button, Element input, String componentId, String locationId, boolean locationIsPublication, String url, String token, int timeout) /*-{
      if (!input.files || !input.files.length) return;
      var finish = $entry(function(status) {
        input.value = "";
        @org.silverpeas.mobile.client.common.Notification::activityStop()();
        if (status === 200) {
          button.@org.silverpeas.mobile.client.apps.documents.pages.widgets.AddFileButton::fileUploadedSuccessfully()();
        } else {
          button.@org.silverpeas.mobile.client.apps.documents.pages.widgets.AddFileButton::fileNotUploaded(I)(status);
        }
      });
      @org.silverpeas.mobile.client.common.Notification::activityStartImmediately()();
      try {
        var xhr = new XMLHttpRequest();
        var fd = new FormData();
        fd.append("componentId", componentId);
        fd.append(locationIsPublication ? "publicationId" : "folderId", locationId);
        for (var i = 0; i < input.files.length; i++) {
          fd.append("upload_file" + i, input.files[i]);
        }
        xhr.open("POST", url, true);
        xhr.timeout = timeout;
        xhr.setRequestHeader("X-Silverpeas-Session", token);
        xhr.onloadend = function() { finish(xhr.status); };
        xhr.send(fd);
      } catch (error) {
        finish(0);
      }
    }-*/;

    private static native void clickOnInputFile(Element elem) /*-{
        elem.click();
    }-*/;

}