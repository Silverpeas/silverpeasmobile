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

package org.silverpeas.mobile.client.apps.suggestionbox;

import org.silverpeas.mobile.client.common.resources.DiscussionConfig;
import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.common.navigation.PageHistory;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineBackground;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.suggestionbox.IdeaDTO.*;
import java.util.List;
import java.util.function.BiConsumer;
import org.silverpeas.mobile.client.common.Notification;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;

public final class CreateIdeaPage extends PageContent {
  private final IdeaMessages msg = GWT.create(IdeaMessages.class);
  private final TextBox title = new TextBox();
  private final TextArea description = new TextArea();
  private final ListBox target = new ListBox();
  private final Label status = new Label();
  private final Button create = new Button(msg.create());

  public CreateIdeaPage(List<Choice> choices, String channel,
      BiConsumer<Request, RestCallback<Idea>> submit, Runnable created) {
    setPageTitle(msg.create());
    FlowPanel content = new FlowPanel();
    content.setStyleName("content ui-content ui-body-a discussion");
    initWidget(content);
    FlowPanel form = new FlowPanel();
    form.setStyleName("discussion-preferences discussion-event-form");
    content.add(form);
    if (channel != null) form.add(new Label(channel));
    for (Choice box : choices) target.addItem(box.label, box.id);
    target.setSelectedIndex(0);
    target.getElement().setAttribute("aria-label", msg.title());
    if (choices.size() > 1) form.add(target);
    else form.add(new Label(choices.get(0).label));
    if (channel != null) form.add(new Label(msg.scope()));
    title.setMaxLength(DiscussionConfig.TITLE);
    description.setVisibleLines(7);
    description.getElement().setAttribute("maxlength", String.valueOf(DiscussionConfig.DESCRIPTION));
    field(form, title, msg.name());
    field(form, description, msg.description());
    status.getElement().setAttribute("role", "alert");
    form.add(status);
    create.addClickHandler(e -> save(submit, created));
    form.add(create);
  }

  private void field(FlowPanel form, TextBoxBase input, String label) {
    input.getElement().setAttribute("aria-label", label);
    form.add(new Label(label));
    form.add(input);
  }

  private void save(BiConsumer<Request, RestCallback<Idea>> submit, Runnable created) {
    if (!create.isEnabled()) return;
    Request request = new Request();
    request.boxId = target.getSelectedValue();
    request.title = title.getText().trim();
    request.description = description.getText().trim();
    if (request.title.isEmpty() || request.description.isEmpty()) {
      status.setText(msg.invalid());
      (request.title.isEmpty() ? title : description).setFocus(true);
      return;
    }
    create.setEnabled(false);
    status.setText("");
    new RestMethodCallbackOnlineBackground<Idea>() {
      private boolean current() {
        return PageHistory.getInstance().getCurrent() == CreateIdeaPage.this;
      }
      @Override public void attempt() {
        if (!current()) return;
        super.attempt();
        submit.accept(request, this);
      }
      @Override public void onSuccess(RestMethod method, Idea result) {
        if (!current()) return;
        created.run();
        back();
        if (result.pending) Notification.alert(msg.pending());
      }
      @Override public void onFailure(RestMethod method, Throwable error) {
        if (!current()) return;
        if (method.getStatusCode() == 401) {
          super.onFailure(method, error);
          return;
        }
        create.setEnabled(true);
        status.setText(msg.failed());
      }
    }.attempt();
  }
}
