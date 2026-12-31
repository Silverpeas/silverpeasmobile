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
import com.google.gwt.dom.client.AnchorElement;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.dom.client.NodeList;
import com.google.gwt.dom.client.Touch;
import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.event.dom.client.KeyCodes;
import com.google.gwt.http.client.Request;
import com.google.gwt.http.client.RequestBuilder;
import com.google.gwt.http.client.RequestCallback;
import com.google.gwt.http.client.RequestException;
import com.google.gwt.http.client.Response;
import com.google.gwt.http.client.URL;
import com.google.gwt.json.client.JSONArray;
import com.google.gwt.json.client.JSONBoolean;
import com.google.gwt.json.client.JSONNumber;
import com.google.gwt.json.client.JSONObject;
import com.google.gwt.json.client.JSONParser;
import com.google.gwt.json.client.JSONString;
import com.google.gwt.json.client.JSONValue;
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.HTML;
import com.google.gwt.user.client.ui.ListBox;
import com.google.gwt.user.client.ui.TextBox;
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.client.pages.search.SearchResultPage;
import org.silverpeas.mobile.client.common.navigation.LinksManager;
import org.silverpeas.mobile.client.common.network.SpMobileRequestBuilder;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.shared.dto.hyperlink.HyperLinkDTO;

import java.util.ArrayList;
import java.util.List;

/** Displays the published Aurora fragments returned for the authenticated user. */
public class AuroraHomepageContent extends FlowPanel {

  private static final String SERVICE_PATH = ApplicationContext.path() + "/services/aurora/homepages/";
  private Request request;

  public AuroraHomepageContent() {
    setStyleName("aurora-mobile-homepage");
  }

  void load(String path, Runnable onLoaded) {
    cancelLoad();
    if (!path.matches("(skins/[a-zA-Z0-9][a-zA-Z0-9_-]{0,79}|spaces/(WA)?[0-9]+)")) {
      return;
    }
    String spaceId = path.startsWith("spaces/") ? path.substring("spaces/".length()) : "";
    try {
      RequestBuilder builder = new SpMobileRequestBuilder(RequestBuilder.GET, SERVICE_PATH + path);
      builder.setHeader("Accept", "application/json");
      request = builder.sendRequest(null, new RequestCallback() {
        @Override
        public void onResponseReceived(Request completed, Response response) {
          request = null;
          if (response.getStatusCode() == Response.SC_OK) {
            try {
              render(JSONParser.parseStrict(response.getText()).isObject().get("rows").isArray(), spaceId);
              setVisible(getWidgetCount() > 0);
              onLoaded.run();
            } catch (RuntimeException e) {
              clear();
              GWT.log("Invalid Aurora homepage response", e);
            }
          } else if (response.getStatusCode() != Response.SC_NOT_FOUND) {
            GWT.log("Aurora homepage request returned HTTP " + response.getStatusCode());
          }
        }

        @Override
        public void onError(Request failed, Throwable error) {
          request = null;
          GWT.log("Could not load the Aurora homepage", error);
        }
      });
    } catch (RequestException e) {
      GWT.log("Could not request the Aurora homepage", e);
    }
  }

  void cancelLoad() {
    if (request != null) {
      request.cancel();
      request = null;
    }
  }

  private void render(JSONArray rows, String spaceId) {
    clear();
    for (int i = 0; i < rows.size(); i++) {
      JSONArray zones = rows.get(i).isObject().get("zones").isArray();
      FlowPanel row = new FlowPanel();
      row.setStyleName("aurora-mobile-row");
      for (int j = 0; j < zones.size(); j++) {
        JSONObject zone = zones.get(j).isObject();
        JSONArray widgets = zone.get("widgets").isArray();
        if (widgets.size() == 0) {
          continue;
        }
        FlowPanel column = new FlowPanel();
        column.setStyleName("aurora-mobile-zone");
        double width = zone.get("width").isNumber().doubleValue();
        column.getElement().getStyle().setProperty("flexGrow", Double.toString(Math.max(1, width)));
        for (int k = 0; k < widgets.size(); k++) {
          column.add(renderWidget(widgets.get(k).isObject(), spaceId));
        }
        row.add(column);
      }
      if (row.getWidgetCount() > 0) {
        add(row);
      }
    }
  }

  private FlowPanel renderWidget(JSONObject widget, String spaceId) {
    FlowPanel card = new FlowPanel();
    card.setStyleName("aurora-mobile-widget");
    JSONString type = widget.get("type") == null ? null : widget.get("type").isString();
    if (type != null) {
      card.getElement().setAttribute("data-widget-type", type.stringValue());
    }
    JSONString title = widget.get("title").isString();
    if (title != null && !title.stringValue().trim().isEmpty()) {
      Element heading = Document.get().createElement("h2");
      heading.setInnerText(title.stringValue());
      card.getElement().appendChild(heading);
    }

    if (type != null && "search".equals(type.stringValue())) {
      card.add(searchControls(spaceId, JSONBoolean.getInstance(true).equals(widget.get("taxonomy"))));
      return card;
    }

    if (type != null && "weather".equals(type.stringValue())) {
      if (widget.get("weather") != null && widget.get("weather").isObject() != null) {
        card.add(new AuroraWeather(SERVICE_PATH + "weather", widget.get("weather").isObject()));
      }
      return card;
    }

    // Only the dedicated Aurora endpoint supplies these server-sanitized fragments.
    HTML fragment = new HTML(widget.get("html").isString().stringValue());
    boolean rss = type != null && "rss".equals(type.stringValue());
    if (rss) {
      NodeList<Element> links = fragment.getElement().getElementsByTagName("a");
      for (int i = 0; i < links.getLength(); i++) {
        AnchorElement link = AnchorElement.as(links.getItem(i));
        if (isExternalWebLink(link.getHref())) {
          link.setTarget("_blank");
          link.setAttribute("rel", "noopener");
        }
      }
    }
    fragment.addClickHandler(event -> openLink(event, fragment, rss));
    card.add(fragment);
    if (type != null && "news".equals(type.stringValue())) {
      Element list = fragment.getElement().getFirstChildElement();
      if (list != null && list.hasClassName("homepage-news-slider") && list.getChildCount() > 1) {
        card.add(newsSliderControls(fragment, list));
      }
    }
    return card;
  }

  private static FlowPanel newsSliderControls(HTML fragment, Element list) {
    int count = list.getChildCount();
    Button previous = new Button("‹");
    previous.getElement().setAttribute("aria-label", list.getAttribute("data-previous"));
    Button next = new Button("›");
    next.getElement().setAttribute("aria-label", list.getAttribute("data-next"));
    Element position = Document.get().createSpanElement();
    position.setAttribute("aria-live", "polite");

    FlowPanel controls = new FlowPanel();
    controls.setStyleName("aurora-mobile-news-controls");
    controls.add(previous);
    controls.getElement().appendChild(position);
    controls.add(next);

    list.setAttribute("data-active", "0");
    list.getChild(0).<Element>cast().addClassName("is-active");
    position.setInnerText("1 / " + count);
    previous.addClickHandler(event -> showNewsSlide(list, position, -1));
    next.addClickHandler(event -> showNewsSlide(list, position, 1));
    bindNewsSwipe(fragment, list, position);
    return controls;
  }

  private static void bindNewsSwipe(HTML fragment, Element list, Element position) {
    final Touch[] start = {null};
    fragment.addTouchStartHandler(event ->
        start[0] = event.getTouches().length() == 1 ? event.getTouches().get(0) : null);
    fragment.addTouchCancelHandler(event -> start[0] = null);
    fragment.addTouchEndHandler(event -> {
      Touch first = start[0];
      start[0] = null;
      if (first == null || event.getTouches().length() != 0
          || event.getChangedTouches().length() != 1) {
        return;
      }
      Touch last = event.getChangedTouches().get(0);
      if (last.getIdentifier() != first.getIdentifier()) {
        return;
      }
      int horizontal = last.getClientX() - first.getClientX();
      int vertical = last.getClientY() - first.getClientY();
      if (Math.abs(horizontal) >= 48 && Math.abs(horizontal) > Math.abs(vertical) * 1.5) {
        event.preventDefault();
        showNewsSlide(list, position, horizontal < 0 ? 1 : -1);
      }
    });
  }

  private static void showNewsSlide(Element list, Element position, int step) {
    int current = Integer.parseInt(list.getAttribute("data-active"));
    int count = list.getChildCount();
    int next = (current + step + count) % count;
    list.getChild(current).<Element>cast().removeClassName("is-active");
    list.getChild(next).<Element>cast().addClassName("is-active");
    list.setAttribute("data-active", Integer.toString(next));
    position.setInnerText((next + 1) + " / " + count);
  }

  private static FlowPanel searchControls(String spaceId, boolean taxonomy) {
    ApplicationMessages messages = GWT.create(ApplicationMessages.class);
    String label = messages.search();
    TextBox input = new TextBox();
    input.getElement().setAttribute("type", "search");
    input.getElement().setAttribute("aria-label", label);
    List<ListBox> axes = new ArrayList<>();
    Runnable search = () -> {
      String query = input.getText().trim();
      List<String> selected = new ArrayList<>();
      for (ListBox axis : axes) {
        String value = axis.getSelectedValue();
        if (value != null && !value.isEmpty()) {
          selected.add(value);
        }
      }
      if (!query.isEmpty() || !selected.isEmpty()) {
        new SearchResultPage().open(query, spaceId, String.join(",", selected));
      }
    };
    input.addKeyDownHandler(event -> {
      if (event.getNativeKeyCode() == KeyCodes.KEY_ENTER) {
        event.preventDefault();
        search.run();
      }
    });
    Button submit = new Button();
    submit.setText(label);
    submit.addClickHandler(event -> search.run());

    FlowPanel controls = new FlowPanel();
    controls.setStyleName("aurora-mobile-search");
    controls.add(input);
    if (taxonomy) {
      FlowPanel filters = new FlowPanel();
      filters.setStyleName("aurora-mobile-search-filters");
      filters.setVisible(false);
      controls.add(filters);
      loadSearchAxes(spaceId, filters, axes);
    }
    controls.add(submit);
    return controls;
  }

  private static void loadSearchAxes(String spaceId, FlowPanel filters, List<ListBox> axes) {
    String url = ApplicationContext.path() + "/services/pdc/filter/used";
    if (!spaceId.isEmpty()) {
      url += "?workspaceId=" + URL.encodeQueryString(spaceId);
    }
    try {
      RequestBuilder builder = new SpMobileRequestBuilder(RequestBuilder.GET, url);
      builder.setHeader("Accept", "application/json");
      builder.sendRequest(null, new RequestCallback() {
        @Override
        public void onResponseReceived(Request request, Response response) {
          if (response.getStatusCode() == Response.SC_OK) {
            try {
              JSONArray data = JSONParser.parseStrict(response.getText()).isObject().get("axis").isArray();
              renderSearchAxes(data, filters, axes);
            } catch (RuntimeException e) {
              axes.clear();
              filters.clear();
              filters.setVisible(false);
              GWT.log("Invalid PdC search filters", e);
            }
          }
        }

        @Override
        public void onError(Request request, Throwable error) {
          GWT.log("Could not load PdC search filters", error);
        }
      });
    } catch (RequestException e) {
      GWT.log("Could not request PdC search filters", e);
    }
  }

  private static void renderSearchAxes(JSONArray data, FlowPanel filters, List<ListBox> axes) {
    for (int i = 0; i < data.size(); i++) {
      JSONObject axis = data.get(i).isObject();
      String name = axis.get("name").isString().stringValue();
      ListBox select = new ListBox();
      select.getElement().setAttribute("aria-label", name);
      select.addItem(name, "");
      JSONArray values = axis.get("values").isArray();
      for (int j = 0; j < values.size(); j++) {
        JSONObject value = values.get(j).isObject();
        String id = value.get("id").isString().stringValue();
        JSONBoolean ascendant = value.get("ascendant") == null ? null : value.get("ascendant").isBoolean();
        if (!"/0/".equals(id) && !JSONBoolean.getInstance(true).equals(ascendant)) {
          String term = value.get("term").isString().stringValue();
          int level = (int) value.get("level").isNumber().doubleValue();
          StringBuilder caption = new StringBuilder();
          for (int depth = 1; depth < level; depth++) {
            caption.append("\u00a0\u00a0");
          }
          caption.append(term);
          JSONValue countValue = value.get("classifiedContentsCount");
          JSONNumber count = countValue == null ? null : countValue.isNumber();
          if (count != null) {
            caption.append(" (").append((int) count.doubleValue()).append(')');
          }
          select.addItem(caption.toString(), axis.get("id") + ":" + id);
        }
      }
      if (select.getItemCount() > 1) {
        axes.add(select);
        filters.add(select);
      }
    }
    filters.setVisible(!axes.isEmpty());
  }

  private static String pageOrigin() {
    return Window.Location.getProtocol() + "//" + Window.Location.getHost();
  }

  private static boolean isExternalWebLink(String url) {
    return (url.startsWith("https://") || url.startsWith("http://"))
        && !url.startsWith(pageOrigin() + "/");
  }

  private void openLink(ClickEvent event, HTML fragment, boolean rss) {
    Element target = Element.as(event.getNativeEvent().getEventTarget());
    while (target != null && target != fragment.getElement()) {
      if ("a".equalsIgnoreCase(target.getTagName())) {
        String href = target.getAttribute("href");
        if (href.isEmpty() || href.startsWith("#") || href.startsWith("mailto:") ||
            event.isControlKeyDown() || event.isMetaKeyDown() || event.isShiftKeyDown() ||
            event.isAltKeyDown()) {
          return;
        }
        String url = AnchorElement.as(target).getHref();
        if (rss && isExternalWebLink(url)) {
          return;
        }
        String origin = pageOrigin();
        boolean sameOrigin = url.startsWith(origin + "/");
        event.preventDefault();
        HyperLinkDTO link = new HyperLinkDTO();
        link.setUrl(sameOrigin ? url.substring(origin.length()) : url);
        link.setInternalLink(sameOrigin);
        link.setOpenNewWindow(!sameOrigin);
        LinksManager.processLink(link);
        return;
      }
      target = target.getParentElement();
    }
  }
}
