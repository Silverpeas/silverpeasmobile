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

import org.silverpeas.mobile.client.common.resources.UiConstants;
import com.google.gwt.core.client.GWT;
import com.google.gwt.i18n.client.NumberFormat;
import com.google.gwt.user.client.ui.*;
import java.util.function.Consumer;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineBackground;
import org.silverpeas.mobile.shared.dto.suggestionbox.IdeaDTO.Rating;
import org.silverpeas.mobile.shared.services.rest.ServiceSuggestionBox;

final class IdeaFeedback extends FlowPanel {
  private final IdeaMessages msg = GWT.create(IdeaMessages.class);
  private final ServiceSuggestionBox ideas = ServicesLocator.getServiceSuggestionBox();
  private final String instance;
  private final String id;
  private final boolean writable;
  private final FlowPanel rating = new FlowPanel();
  IdeaFeedback(String instance, String id, boolean writable) {
    this.instance = instance;
    this.id = id;
    this.writable = writable;
    rating.setStyleName("idea-detail idea-rating");
    rating.getElement().setAttribute("aria-live", "polite");
    add(rating);
  }

  @Override protected void onLoad() {
    super.onLoad();
    loadRating();
  }

  private <T> void call(Consumer<RestCallback<T>> request, Consumer<T> done, Runnable failed) {
    new RestMethodCallbackOnlineBackground<T>() {
      @Override public void attempt() {
        if (!isAttached()) return;
        super.attempt();
        request.accept(this);
      }
      @Override public void onSuccess(RestMethod method, T result) {
        if (isAttached()) done.accept(result);
      }
      @Override public void onFailure(RestMethod method, Throwable cause) {
        if (!isAttached()) return;
        if (method.getStatusCode() == 401) super.onFailure(method, cause);
        else failed.run();
      }
    }.attempt();
  }

  private void retry(FlowPanel panel, String message, Runnable action) {
    panel.clear();
    panel.add(new Label(message));
    Button button = new Button(msg.retry());
    button.addClickHandler(e -> action.run());
    panel.add(button);
  }

  private void loadRating() {
    rating.clear();
    rating.add(new Label(msg.loading()));
    this.<Rating>call(cb -> ideas.rating(instance, id, cb), this::renderRating,
        () -> retry(rating, msg.ratingError(), this::loadRating));
  }

  private void renderRating(Rating data) {
    rating.clear();
    int total = data.numberOfRaterRatings;
    String average = NumberFormat.getFormat("0.#").format(data.ratingAverage);
    rating.add(new Label(total == 0 ? msg.unrated() :
        msg.average() + " " + average + " / " + UiConstants.RATING_STARS + " (" + total + ")"));
    if (!writable) return;
    FlowPanel stars = new FlowPanel();
    stars.setStyleName("idea-stars");
    stars.getElement().setAttribute("role", "group");
    stars.getElement().setAttribute("aria-label", msg.myRating());
    stars.add(new Label(msg.myRating()));
    for (int i = 1; i <= UiConstants.RATING_STARS; i++) {
      final int value = i;
      Button star = new Button();
      star.setText(i <= data.raterRatingValue ? "★" : "☆");
      star.getElement().setAttribute("aria-label", i + " / " + UiConstants.RATING_STARS);
      star.getElement().setAttribute("aria-pressed", String.valueOf(i == data.raterRatingValue));
      star.addClickHandler(e -> rate(value));
      stars.add(star);
    }
    rating.add(stars);
    if (data.raterRatingValue > 0) {
      Button remove = new Button(msg.removeRating());
      remove.addClickHandler(e -> rate(0));
      rating.add(remove);
    }
  }

  private void rate(int value) {
    rating.clear();
    rating.add(new Label(msg.loading()));
    this.<Rating>call(cb -> ideas.rate(instance, id, value, cb), this::renderRating,
        () -> retry(rating, msg.ratingError(), this::loadRating));
  }
}
