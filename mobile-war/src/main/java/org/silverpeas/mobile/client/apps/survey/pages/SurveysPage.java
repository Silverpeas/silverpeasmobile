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

package org.silverpeas.mobile.client.apps.survey.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.ui.Widget;
import org.silverpeas.mobile.client.apps.favorites.pages.widgets.AddToFavoritesButton;
import org.silverpeas.mobile.client.apps.survey.events.app.SurveysLoadEvent;
import org.silverpeas.mobile.client.apps.survey.events.pages.*;
import org.silverpeas.mobile.client.apps.survey.pages.widgets.SurveyItem;
import org.silverpeas.mobile.client.apps.survey.resources.SurveyMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.navigation.PageHistory;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineBackground;
import org.silverpeas.mobile.client.components.base.widgets.AddButton;
import org.silverpeas.mobile.shared.dto.survey.VoteDTO;
import org.silverpeas.mobile.shared.services.rest.ServiceSurvey;
import org.silverpeas.mobile.client.components.UnorderedList;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.survey.SurveyDTO;

import java.util.Iterator;
import java.util.List;

public class SurveysPage extends PageContent implements SurveyPagesEventHandler {

  private static SurveyPageUiBinder uiBinder = GWT.create(SurveyPageUiBinder.class);

  @UiField(provided = true) protected SurveyMessages msg = null;

  @UiField
  UnorderedList surveys;

  private AddToFavoritesButton favorite = new AddToFavoritesButton();
  private final String instanceId;
  private List<SurveyDTO> data;

  interface SurveyPageUiBinder extends UiBinder<Widget, SurveysPage> {
  }

  public SurveysPage(String instanceId) {
    this.instanceId = instanceId;
    msg = GWT.create(SurveyMessages.class);
    setPageTitle(instanceId.startsWith("pollingStation") ? msg.voteTitle() : msg.title());
    initWidget(uiBinder.createAndBindUi(this));
    EventBus.getInstance().addHandler(AbstractSurveyPagesEvent.TYPE, this);
    EventBus.getInstance().fireEvent(new SurveysLoadEvent());
    addActionMenu(favorite);
    if (instanceId.startsWith("pollingStation")) loadCreationRights();
  }

  private void loadCreationRights() {
    ServiceSurvey service = ServicesLocator.getServiceSurvey();
    new RestMethodCallbackOnlineBackground<List<VoteDTO.Choice>>() {
      @Override public void attempt() {
        super.attempt();
        service.voteOptions(instanceId, this);
      }

      @Override public void onSuccess(RestMethod method, List<VoteDTO.Choice> choices) {
        if (choices.isEmpty() || PageHistory.getInstance().getCurrent() != SurveysPage.this) return;
        AddButton add = new AddButton();
        add.setId("add-vote");
        add.getElement().setAttribute("title", msg.createVote());
        add.setCallback(() -> new CreateVotePage(choices, null,
            (vote, callback) -> service.createVote(instanceId, vote, callback),
            () -> EventBus.getInstance().fireEvent(new SurveysLoadEvent())).show());
        addActionShortcut(add);
      }

      @Override public void onFailure(RestMethod method, Throwable error) {
        // Listing and answering remain available even if creation is unavailable.
        if (method.getStatusCode() == 401) super.onFailure(method, error);
      }
    }.attempt();
  }

  @Override
  public void stop() {
    super.stop();
    EventBus.getInstance().removeHandler(AbstractSurveyPagesEvent.TYPE, this);
  }

  @Override
  public void onSurveysLoad(final SurveysLoadedEvent event) {
    if (!instanceId.equals(event.getInstanceId())) return;
    this.data = event.getSurveys();
    surveys.clear();

    SurveyItem itemEntete = new SurveyItem();
    SurveyDTO entete = new SurveyDTO();
    entete.setId("0");
    entete.setName(msg.nameColumn());
    entete.setNbVotes(msg.participantsColumn());
    entete.setEndDate(msg.closingDateColumn());
    itemEntete.setData(entete);
    surveys.add(itemEntete);
    for (SurveyDTO survey : data) {
      SurveyItem item = new SurveyItem(instanceId.startsWith("pollingStation") ? msg.voteTitle() : null);
      item.setData(survey);
      surveys.add(item);
    }

    favorite.init(instanceId, instanceId, ContentsTypes.Component.name(), getPageTitle());
  }

  @Override
  public void onSurveyLoad(final SurveyLoadedEvent event) { }

  @Override
  public void onUpdateParticipationNumber(
      final UpdateParticipationNumberEvent event) {
    Iterator it = surveys.iterator();
    while (it.hasNext()) {
      SurveyItem item = (SurveyItem) it.next();
      SurveyDTO data = item.getData();
      if (data.getId().equals(event.getSurvey().getId())) {
        data.setNbVotes(String.valueOf(event.getSurvey().getNbParticipation()));
        item.setData(data);
      }
    }
  }
}