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

package org.silverpeas.mobile.client.components.homepage;

import com.google.gwt.core.client.GWT;
import com.google.gwt.http.client.Request;
import com.google.gwt.http.client.RequestBuilder;
import com.google.gwt.http.client.RequestCallback;
import com.google.gwt.http.client.RequestException;
import com.google.gwt.http.client.Response;
import com.google.gwt.http.client.URL;
import com.google.gwt.json.client.JSONArray;
import com.google.gwt.json.client.JSONObject;
import com.google.gwt.json.client.JSONParser;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Image;
import com.google.gwt.user.client.ui.Label;
import com.google.gwt.user.client.ui.ListBox;
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.client.common.network.SpMobileRequestBuilder;
import org.silverpeas.mobile.client.resources.ApplicationMessages;

/** Read-only weather forecasts for the cities configured in Aurora. */
final class AuroraWeather extends FlowPanel {

  private static final String ICON_PATH = ApplicationContext.path() + "/look/jsp/imgDesign/meteo/meteo_";
  private final ListBox cities = new ListBox();
  private final Label status = new Label();
  private final FlowPanel forecasts = new FlowPanel();
  private final String endpoint;
  private final String today;
  private final String tomorrow;
  private final String unavailable;
  private Request request;

  AuroraWeather(String endpoint, JSONObject weather) {
    this.endpoint = endpoint;
    today = text(weather, "today");
    tomorrow = text(weather, "tomorrow");
    unavailable = text(weather, "unavailable");
    JSONArray configuredCities = weather.get("cities").isArray();
    for (int i = 0; i < configuredCities.size(); i++) {
      JSONObject city = configuredCities.get(i).isObject();
      cities.addItem(text(city, "name"), text(city, "id"));
    }
    ApplicationMessages messages = GWT.create(ApplicationMessages.class);
    cities.getElement().setAttribute("aria-label", messages.weatherCity());
    cities.addChangeHandler(event -> loadForecast());
    status.getElement().setAttribute("role", "status");
    forecasts.setStyleName("aurora-mobile-weather-days");
    setStyleName("aurora-mobile-weather");
    add(cities);
    add(status);
    add(forecasts);
  }

  @Override
  protected void onLoad() {
    super.onLoad();
    loadForecast();
  }

  @Override
  protected void onUnload() {
    cancelRequest();
    super.onUnload();
  }

  private void cancelRequest() {
    if (request != null) {
      request.cancel();
      request = null;
    }
  }

  private void loadForecast() {
    cancelRequest();
    forecasts.clear();
    status.setText("");
    int selection = cities.getSelectedIndex();
    if (selection < 0) {
      return;
    }
    String city = URL.encodeQueryString(cities.getValue(selection));
    try {
      RequestBuilder builder = new SpMobileRequestBuilder(RequestBuilder.GET,
          endpoint + "?city=" + city);
      builder.setHeader("Accept", "application/json");
      request = builder.sendRequest(null, new RequestCallback() {
        @Override
        public void onResponseReceived(Request completed, Response response) {
          if (request != completed) {
            return;
          }
          request = null;
          if (response.getStatusCode() == Response.SC_OK) {
            try {
              render(JSONParser.parseStrict(response.getText()).isArray());
              return;
            } catch (RuntimeException e) {
              forecasts.clear();
            }
          }
          status.setText(unavailable);
        }

        @Override
        public void onError(Request failed, Throwable error) {
          if (request == failed) {
            request = null;
            status.setText(unavailable);
          }
        }
      });
    } catch (RequestException e) {
      status.setText(unavailable);
    }
  }

  private void render(JSONArray days) {
    if (days.size() == 0) {
      status.setText(unavailable);
      return;
    }
    for (int i = 0; i < days.size(); i++) {
      JSONObject day = days.get(i).isObject();
      FlowPanel card = new FlowPanel();
      card.setStyleName("aurora-mobile-weather-day");
      card.add(new Label(number(day, "day") == 0 ? today : tomorrow));
      Image icon = new Image(ICON_PATH + number(day, "icon") + ".png");
      icon.setAltText(text(day, "description"));
      card.add(icon);
      Label temperatures = new Label(number(day, "min") + "° / " + number(day, "max") + "°");
      temperatures.setStyleName("aurora-mobile-weather-temperatures");
      card.add(temperatures);
      forecasts.add(card);
    }
  }

  private static int number(JSONObject object, String key) {
    return (int) object.get(key).isNumber().doubleValue();
  }

  private static String text(JSONObject object, String key) {
    return object.get(key) == null ? "" : object.get(key).isString().stringValue();
  }
}
