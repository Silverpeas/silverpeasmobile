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
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import com.google.gwt.user.client.ui.TextArea;
import com.google.gwt.user.client.ui.TextBox;
import org.silverpeas.mobile.client.apps.documents.resources.DocumentsMessages;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.documents.PublicationDTO;
import org.silverpeas.mobile.shared.dto.documents.SimpleDocumentDTO;
import org.silverpeas.mobile.shared.dto.documents.TopicDTO;

final class EditMetadataPage extends PageContent {
  private static final DocumentsMessages msg = GWT.create(DocumentsMessages.class);
  private final TextBox name = new TextBox();
  private final TextArea description = new TextArea();
  private final Button save = new Button(msg.metadataSave());
  private final Label error = new Label();
  private final String originalName;
  private final String originalDescription;
  private boolean saved;

  EditMetadataPage(PublicationDTO pub, SimpleDocumentDTO file, Command refresh) {
    this(file == null ? msg.editPublication() : msg.editFile(),
        file == null ? pub.getEditableName() : file.getTitle(),
        file == null ? pub.getDescription() : file.getDescription(),
        file == null ? pub.getDescriptionMode() : "1", file, false, false, refresh,
        (title, text, oldTitle, oldText, callback) -> ServicesLocator.getServiceDocuments()
            .editMetadata(pub.getInstanceId(), pub.getId(), file == null ? null : file.getId(),
                title, text, oldTitle, oldText, callback));
  }

  EditMetadataPage(String instance, TopicDTO topic, boolean create, Command refresh) {
    this(create ? msg.createFolder() : msg.editFolder(), create ? "" : topic.getName(),
        create ? "" : topic.getDescription(), "1", null, true, create, refresh,
        (title, text, oldTitle, oldText, callback) -> {
          String id = topic.getId() == null ? "0" : topic.getId();
          if (create && topic.isFolderCreationViaRest()) {
            ServicesLocator.getRestServiceDocuments().createFolder(instance, id, title, text, callback);
          } else {
            ServicesLocator.getServiceDocuments().saveFolder(instance, id, create,
                title, text, oldTitle, oldText, callback);
          }
        });
  }

  private interface SaveAction {
    void send(String title, String text, String oldTitle, String oldText, RestCallback<Boolean> callback);
  }

  private EditMetadataPage(String pageTitle, String initialName, String initialText, String mode,
      SimpleDocumentDTO file, boolean folder, boolean create, Command refresh, SaveAction action) {
    boolean nameRequired = file == null;
    setPageTitle(pageTitle);
    if (create) save.setText(msg.createFolderSubmit());
    FlowPanel form = new FlowPanel();
    form.setStyleName("content ui-body-a guard-unsaved ged-metadata");
    initWidget(form);
    if (file != null) form.add(new Label(file.getFileName()));
    String label = nameRequired ? msg.metadataName() + " *" : msg.metadataTitle();
    form.add(new Label(label));
    name.getElement().setAttribute("aria-label", label);
    name.setMaxLength(folder ? TopicDTO.NAME_LIMIT : 400);
    name.setText(initialName);
    originalName = name.getText();
    form.add(name);
    boolean required = "2".equals(mode);
    description.setText(initialText);
    originalDescription = description.getText();
    if (!"0".equals(mode)) {
      String caption = msg.metadataDescription() + (required ? " *" : "");
      form.add(new Label(caption));
      description.getElement().setAttribute("aria-label", caption);
      description.getElement().setAttribute("maxlength", folder ? String.valueOf(TopicDTO.DESCRIPTION_LIMIT) : "2000");
      description.setVisibleLines(5);
      form.add(description);
    }
    error.getElement().setAttribute("role", "alert");
    form.add(error);
    save.setStyleName("btn-validate ui-link");
    form.add(save);
    save.addClickHandler(event -> {
      if ((nameRequired && name.getText().trim().isEmpty()) ||
          (required && description.getText().trim().isEmpty())) {
        error.setText(msg.metadataInvalid());
      } else if (!changed()) {
        back();
      } else {
        submit(action, refresh, file, create ? msg.folderCreated() : msg.metadataSaved());
      }
    });
  }

  private boolean changed() {
    return !name.getText().equals(originalName) || !description.getText().equals(originalDescription);
  }

  @Override
  public boolean canLeave() {
    return saved || (save.isEnabled() && (!changed() || Window.confirm(msg.metadataDiscard())));
  }

  private void submit(SaveAction action, Command refresh, SimpleDocumentDTO file, String successMessage) {
    save.setEnabled(false);
    name.setEnabled(false);
    description.setEnabled(false);
    action.send(name.getText(), description.getText(),
        originalName, originalDescription, new RestCallback<Boolean>() {
          @Override
          public void onFailure(RestMethod method, Throwable cause) {
            save.setEnabled(true);
            name.setEnabled(true);
            description.setEnabled(true);
            error.setText(method != null && method.getStatusCode() == 409
                ? msg.metadataConflict() : msg.metadataFailed());
          }

          @Override
          public void onSuccess(RestMethod method, Boolean success) {
            if (!Boolean.TRUE.equals(success)) {
              onFailure(method, null);
              return;
            }
            if (file != null) {
              file.setTitle(name.getText().trim());
              file.setDescription(description.getText());
            }
            saved = true;
            if (EditMetadataPage.this.isVisible()) back();
            refresh.execute();
            Snackbar.show(successMessage, Snackbar.DELAY, Snackbar.INFO);
          }
        });
  }
}
