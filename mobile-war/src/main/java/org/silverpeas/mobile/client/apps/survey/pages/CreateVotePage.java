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

package org.silverpeas.mobile.client.apps.survey.pages;

import org.silverpeas.mobile.client.common.resources.DiscussionConfig;
import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.ui.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.BiConsumer;
import org.silverpeas.mobile.client.apps.survey.resources.SurveyMessages;
import org.silverpeas.mobile.client.common.navigation.PageHistory;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineBackground;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.survey.VoteDTO;

public final class CreateVotePage extends PageContent {
  private final SurveyMessages msg = GWT.create(SurveyMessages.class);
  private final ListBox target = new ListBox();
  private final TextBox question = new TextBox();
  private final List<TextBox> answers = new ArrayList<>();
  private final FlowPanel rows = new FlowPanel();
  private final Button add = new Button(msg.addAnswer());
  private final CheckBox multiple = new CheckBox(msg.multiple());
  private final CheckBox anonymous = new CheckBox(msg.anonymous());
  private final Button create = new Button(msg.createVote());
  private final Label status = new Label();
  private final List<VoteDTO.Choice> choices;
  private final BiConsumer<VoteDTO.Request, RestCallback<Void>> submit;
  private final Runnable created;
  private boolean anonymousPreference;

  public CreateVotePage(List<VoteDTO.Choice> choices, String channel,
      BiConsumer<VoteDTO.Request, RestCallback<Void>> submit, Runnable created) {
    this.choices = choices;
    this.submit = submit;
    this.created = created;
    setPageTitle(msg.createVote());
    FlowPanel content = new FlowPanel();
    content.setStyleName("content ui-content ui-body-a discussion");
    initWidget(content);
    FlowPanel form = new FlowPanel();
    form.setStyleName("discussion-preferences vote-form");
    content.add(form);
    if (channel != null) form.add(new Label(channel));
    for (VoteDTO.Choice choice : choices) target.addItem(choice.label, choice.id);
    target.setSelectedIndex(0);
    target.getElement().setAttribute("aria-label", msg.voteTarget());
    target.addChangeHandler(event -> applyAnonymous());
    if (choices.size() > 1) form.add(target);
    else form.add(new Label(choices.get(0).label));
    if (channel != null) form.add(new Label(msg.voteScope()));
    question.setMaxLength(DiscussionConfig.TITLE);
    hint(question, msg.voteQuestion());
    form.add(question);
    form.add(rows);
    for (int i = 0; i < DiscussionConfig.VOTE_MIN; i++) addAnswer();
    add.addClickHandler(event -> addAnswer().setFocus(true));
    form.add(add);
    form.add(multiple);
    form.add(anonymous);
    anonymous.addValueChangeHandler(event -> anonymousPreference = event.getValue());
    applyAnonymous();
    status.getElement().setAttribute("role", "alert");
    status.setStyleName("vote-error");
    form.add(status);
    create.addClickHandler(event -> save());
    form.add(create);
  }

  private void applyAnonymous() {
    boolean forced = choices.get(target.getSelectedIndex()).forcedAnonymous;
    anonymous.setValue(forced || anonymousPreference);
    anonymous.setEnabled(!forced);
    anonymous.setText(forced ? msg.forcedAnonymous() : msg.anonymous());
  }

  private static void hint(TextBox field, String label) {
    field.getElement().setAttribute("placeholder", label);
    field.getElement().setAttribute("aria-label", label);
  }

  private TextBox addAnswer() {
    FlowPanel row = new FlowPanel();
    row.setStyleName("vote-answer");
    TextBox input = new TextBox();
    input.setMaxLength(DiscussionConfig.VOTE_ANSWER);
    answers.add(input);
    row.add(input);
    Button remove = new Button("×");
    remove.addClickHandler(event -> {
      answers.remove(input);
      rows.remove(row);
      updateRows();
    });
    row.add(remove);
    rows.add(row);
    updateRows();
    return input;
  }

  private void updateRows() {
    for (int i = 0; i < answers.size(); i++) {
      hint(answers.get(i), msg.voteAnswer() + " " + (i + 1));
      Widget remove = ((FlowPanel) rows.getWidget(i)).getWidget(1);
      remove.getElement().setAttribute("aria-label", msg.removeAnswer() + " " + (i + 1));
      remove.setVisible(answers.size() > DiscussionConfig.VOTE_MIN);
    }
    add.setVisible(answers.size() < DiscussionConfig.VOTE_MAX);
  }

  private void save() {
    if (!create.isEnabled()) return;
    VoteDTO.Request vote = new VoteDTO.Request();
    vote.instanceId = target.getSelectedValue();
    vote.question = question.getText().trim();
    if (vote.question.isEmpty()) {
      invalid(question);
      return;
    }
    vote.answers = new String[answers.size()];
    HashSet<String> unique = new HashSet<>();
    for (int i = 0; i < answers.size(); i++) {
      String answer = answers.get(i).getText().trim();
      if (answer.isEmpty() || !unique.add(answer.toLowerCase())) {
        invalid(answers.get(i));
        return;
      }
      vote.answers[i] = answer;
    }
    vote.multiple = multiple.getValue();
    vote.anonymous = anonymous.getValue();
    status.setText("");
    create.setEnabled(false);
    new RestMethodCallbackOnlineBackground<Void>() {
      @Override public void attempt() {
        if (!current()) return;
        super.attempt();
        submit.accept(vote, this);
      }

      @Override public void onSuccess(RestMethod method, Void result) {
        if (!current()) return;
        created.run();
        back();
      }

      @Override public void onFailure(RestMethod method, Throwable error) {
        if (!current()) return;
        if (method.getStatusCode() == 401) {
          super.onFailure(method, error);
          return;
        }
        create.setEnabled(true);
        status.setText(msg.voteFailed());
      }
    }.attempt();
  }

  private void invalid(TextBox field) {
    status.setText(msg.invalidVote());
    field.setFocus(true);
  }

  private boolean current() {
    return PageHistory.getInstance().getCurrent() == this;
  }
}
