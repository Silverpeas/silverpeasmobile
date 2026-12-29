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

import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.comments.CommentDTO;
import static org.silverpeas.mobile.client.apps.comments.pages.CommentsPage.*;

final class CommentEditPage extends PageContent {
  private boolean saving;

  CommentEditPage(CommentsPage source, CommentDTO original) {
    setPageTitle(msg.editTitle());
    FlowPanel body = panel("content ui-body-a cm cm-edit");
    initWidget(body);
    body.add(label(source.title, "cm-title"));
    TextArea field = new TextArea();
    field.setText(original.getText());
    field.getElement().setAttribute("aria-label", msg.editTitle());
    body.add(field);
    Label counter = new Label();
    body.add(counter);
    FlowPanel actions = panel("cm-line");
    Button cancel = button(msg.cancel(), this::back);
    Button save = button(msg.save(), () -> {});
    save.setStyleName("cm-save");
    actions.add(cancel);
    actions.add(save);
    body.add(actions);
    Runnable validate = () -> validate(field, counter, save, source.maxLength);
    input(field, validate);
    validate.run();
    save.addClickHandler(e -> {
      if (saving || !save.isEnabled()) return;
      saving = true;
      save.setEnabled(false);
      cancel.setEnabled(false);
      field.setReadOnly(true);
      source.update(original, field.getText().trim(), () -> {
        saving = false;
        if (isVisible()) back();
      }, () -> {
        saving = false;
        field.setReadOnly(false);
        cancel.setEnabled(true);
        validate.run();
      });
    });
  }

  @Override public boolean canLeave() { return !saving; }
}
