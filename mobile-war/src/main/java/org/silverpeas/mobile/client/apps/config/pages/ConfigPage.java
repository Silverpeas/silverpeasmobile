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

package org.silverpeas.mobile.client.apps.config.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.core.client.JsArrayInteger;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.dom.client.InputElement;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import com.google.gwt.user.client.ui.ListBox;
import com.google.gwt.user.client.ui.RadioButton;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.config.events.app.UpdateConfigEvent;
import org.silverpeas.mobile.client.apps.config.resources.ConfigMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.PushNotificationsManager;
import org.silverpeas.mobile.client.common.ScreenWakeLock;
import org.silverpeas.mobile.client.common.auth.BiometricAuthHelper;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.pages.main.ShareApplicationPage;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.shared.dto.configuration.Config;

public class ConfigPage extends PageContent {
  private enum Section { MENU, NAVIGATION, HOME, PUSH, DISPLAY, SECURITY, ABOUT, DIAGNOSTICS }
  private final ConfigMessages msg = GWT.create(ConfigMessages.class);
  private final FlowPanel panel = new FlowPanel();
  private final Section section;
  private final Config config;
  private static final String BIO = "authentification.biometrics";

  public ConfigPage() {
    this(Section.MENU, SpMobil.getConfiguration());
  }

  private ConfigPage(Section section, Config config) {
    this.section = section;
    this.config = config;
    panel.setStyleName("content sp-config");
    initWidget(panel);
    setPageTitle(title(section));
    switch (section) {
      case NAVIGATION: new NavigationEditor(panel, msg); break;
      case HOME: home(); break;
      case PUSH: push(); break;
      case DISPLAY: display(); break;
      case SECURITY: security(); break;
      case ABOUT: about(); break;
      case DIAGNOSTICS: diagnostics(); break;
      default: break;
    }
  }

  private String title(Section s) {
    switch (s) {
      case NAVIGATION: return msg.navigation();
      case HOME: return msg.homePage();
      case PUSH: return msg.notifications();
      case DISPLAY: return msg.display();
      case SECURITY: return msg.security();
      case ABOUT: return msg.about();
      case DIAGNOSTICS: return msg.diagnostics();
      default: return msg.title();
    }
  }

  @Override
  public void setVisible(boolean visible) {
    super.setVisible(visible);
    if (visible && section == Section.MENU) menu();
  }

  @Override
  public void stop() {
    if (section == Section.PUSH) releasePush(panel.getElement());
    super.stop();
  }

  private static native void releasePush(Element element) /*-{
    if ($wnd.spPushPanel === element) $wnd.spPushPanel = null;
  }-*/;

  private boolean enabled(String key, boolean fallback) {
    return Boolean.parseBoolean(ResourcesManager.getParam(key, String.valueOf(fallback)));
  }

  private void menu() {
    panel.clear();
    int count = 0;
    for (boolean selected : new boolean[]{config.isNewsDisplay(), config.isLastPublicationsDisplay(),
        config.isLastEventsDisplay(), config.isFavoritesDisplay(), config.isShortCutsDisplay(),
        config.isShortCutsToolsDisplay()}) {
      if (selected) count++;
    }
    entry(Section.HOME, msg.blocksCount(count));
    if (enabled("push.notification.enabled", false)) {
      entry(Section.PUSH, pushActive() ? msg.pushOn() : msg.pushOff());
    }
    entry(Section.DISPLAY, msg.displayHint());
    if (SpMobil.getMainPage().getNavigation().enabled) {
      entry(Section.NAVIGATION, msg.navigationHint());
    }
    if (enabled(BIO, false)) {
      boolean registered = BiometricAuthHelper.isRegistered();
      entry(Section.SECURITY, !BiometricAuthHelper.isSupported() ? msg.unavailable() :
          !registered ? msg.bioOff() : timeout() < 0 ? msg.bioOn() : msg.after(duration(timeout())));
    }
    entry(Section.ABOUT, applicationName() + " " + ResourcesManager.getParam("build.version"));
  }

  private static native boolean pushActive() /*-{
    return !!($wnd.spPush && $wnd.spPush.isActive && $wnd.spPush.isActive());
  }-*/;

  private void entry(Section s, String hint) {
    Button b = button(title(s), "cfg-entry cfg-" + s.name().toLowerCase());
    Element detail = Document.get().createElement("small");
    detail.setInnerText(hint);
    b.getElement().appendChild(detail);
    b.addClickHandler(e -> new ConfigPage(s, config).show());
  }

  private Button button(String text, String style) {
    Button b = new Button();
    b.setText(text);
    b.setStyleName(style);
    b.getElement().setAttribute("type", "button");
    panel.add(b);
    return b;
  }

  private Label label(String text, String style) {
    Label l = new Label(text);
    l.setStyleName(style);
    panel.add(l);
    return l;
  }

  private void heading(String text) {
    Label h = label(text, "cfg-heading");
    h.getElement().setAttribute("role", "heading");
    h.getElement().setAttribute("aria-level", "2");
  }

  private Button toggle(String title, boolean on) {
    Button b = button(title, "cfg-switch");
    b.getElement().setAttribute("role", "switch");
    b.getElement().setAttribute("aria-checked", String.valueOf(on));
    return b;
  }

  private interface Change { void apply(boolean value); }

  private void preference(String title, boolean on, Change change) {
    Button b = toggle(title, on);
    b.addClickHandler(e -> {
      boolean next = !"true".equals(b.getElement().getAttribute("aria-checked"));
      change.apply(next);
      b.getElement().setAttribute("aria-checked", String.valueOf(next));
      save();
    });
  }

  private void save() {
    EventBus.getInstance().fireEvent(new UpdateConfigEvent(config));
  }

  private void home() {
    heading(msg.blocks());
    preference(msg.lastNews(), config.isNewsDisplay(), config::setNewsDisplay);
    preference(msg.lastPublications(), config.isLastPublicationsDisplay(), config::setLastPublicationsDisplay);
    preference(msg.events(), config.isLastEventsDisplay(), config::setLastEventsDisplay);
    preference(msg.favorites(), config.isFavoritesDisplay(), config::setFavoritesDisplay);
    preference(msg.shortcurts(), config.isShortCutsDisplay(), config::setShortCutsDisplay);
    preference(msg.tools(), config.isShortCutsToolsDisplay(), config::setShortCutsToolsDisplay);
    label(msg.homeHint(), "cfg-note");
  }

  private void push() {
    heading(msg.device());
    toggle(msg.receive(), false).addStyleName("push-toggle");
    label("", "push-status cfg-note").getElement().setAttribute("role", "status");
    heading(msg.pushContent());
    FlowPanel choices = new FlowPanel();
    choices.setStyleName("push-choices");
    choices.getElement().setAttribute("role", "radiogroup");
    choices.getElement().setAttribute("aria-label", msg.pushContent());
    panel.add(choices);
    pushChoice(choices, "private", msg.pushPrivate());
    pushChoice(choices, "sender", msg.pushSender());
    pushChoice(choices, "detailed", msg.pushDetailed());
    label(msg.pushWarning(), "cfg-note push-warning");
    label(msg.pushRestricted(), "cfg-note push-restricted");
    heading(msg.verification());
    button(msg.test(), "cfg-action push-test");
    label(msg.pushHint(), "cfg-note cfg-test-hint");
    PushNotificationsManager.configure(panel.getElement());
  }

  private void pushChoice(FlowPanel group, String value, String title) {
    RadioButton choice = new RadioButton("spmobile-push-preview", title);
    choice.setStyleName("cfg-filter cfg-push-choice");
    choice.setFormValue(value);
    choice.setEnabled(false);
    group.add(choice);
  }

  private void display() {
    heading(msg.fontSize());
    label(msg.preview(), "cfg-preview");
    Element row = label("", "cfg-range").getElement();
    InputElement range = Document.get().createTextInputElement();
    range.setAttribute("type", "range");
    range.setAttribute("min", String.valueOf(SpMobil.minFontSize()));
    range.setAttribute("max", String.valueOf(SpMobil.maxFontSize()));
    range.setAttribute("aria-label", msg.fontSize());
    range.setValue(String.valueOf(config.getFontSize()));
    range.setAttribute("step", "1");
    row.appendChild(range);
    bindSize(range, Config.getDefaultConfig().getFontSize());
    heading(msg.filters());
    FlowPanel filters = new FlowPanel();
    filters.getElement().setAttribute("role", "radiogroup");
    filters.getElement().setAttribute("aria-label", msg.filters());
    panel.add(filters);
    filter(filters, msg.standard(), "standard", config.isStandard(), config::setStandard);
    filter(filters, msg.grayscale(), "grayscale", config.isGrayscale(), config::setGrayscale);
    filter(filters, msg.sepia(), "sepia", config.isSepia(), config::setSepia);
    filter(filters, msg.inverse(), "inverse", config.isInverse(), config::setInverse);
    if (ScreenWakeLock.isAvailable()) {
      heading(msg.screen());
      Button b = toggle(msg.wakeLock(), ScreenWakeLock.isEnabled());
      b.addClickHandler(e -> {
        ScreenWakeLock.setEnabled(!ScreenWakeLock.isEnabled());
        b.getElement().setAttribute("aria-checked", String.valueOf(ScreenWakeLock.isEnabled()));
      });
    }
  }

  private native void bindSize(InputElement range, int standard) /*-{
    var self = this;
    var rail = $doc.createElement("div");
    rail.className = "cfg-rail";
    rail.setAttribute("aria-hidden", "true");
    range.parentNode.insertBefore(rail, range);
    var min = +range.min, max = +range.max, span = max - min;
    function position(value) {
      return (span ? (value - min) * 100 / span : 50) + "%";
    }
    function marker(name, value, text) {
      var element = $doc.createElement("span");
      element.className = name;
      element.style.left = position(value);
      if (text) element.textContent = text;
      rail.appendChild(element);
      return element;
    }
    // Keep an oversized custom range readable without changing the one-point step.
    var step = Math.max(1, Math.ceil(span / 20));
    var ticks = [];
    for (var n = min; n < max; n += step) ticks.push(marker("cfg-tick", n));
    ticks.push(marker("cfg-tick", max));
    marker("cfg-mark", min, String(min));
    if (max !== min) marker("cfg-mark", max, String(max));
    if (Math.min(standard - min, max - standard) >= span / 8 && span > 0) {
      marker("cfg-mark", standard, String(standard));
    }
    range.disabled = span === 0;
    var bubble = marker("cfg-bubble", +range.value);
    function refresh() {
      var value = +range.value;
      var text = self.@org.silverpeas.mobile.client.apps.config.pages.ConfigPage::points(I)(value);
      rail.style.setProperty("--progress", position(value));
      for (var i = 0; i < ticks.length; i++) {
        ticks[i].classList.toggle("cfg-past", Math.min(min + i * step, max) <= value);
      }
      bubble.style.left = position(value);
      bubble.textContent = text;
      range.setAttribute("aria-valuetext", text);
    }
    refresh();
    range.oninput = $entry(function() {
      refresh();
      @org.silverpeas.mobile.client.SpMobil::setFontSize(I)(+range.value);
    });
    range.onchange = $entry(function() {
      refresh();
      self.@org.silverpeas.mobile.client.apps.config.pages.ConfigPage::saveSize(I)(+range.value);
    });
  }-*/;

  private String points(int value) {
    return msg.points(value);
  }

  private void saveSize(int value) {
    if (config.getFontSize() == value) return;
    config.setFontSize(value);
    save();
  }

  private void filter(FlowPanel group, String title, String style, boolean active, Change select) {
    RadioButton radio = new RadioButton("spmobile-color-filter", title);
    radio.setStyleName("cfg-filter cfg-filter-" + style);
    radio.setValue(active);
    radio.addValueChangeHandler(event -> {
      if (!event.getValue()) return;
      select.apply(true);
      SpMobil.setFilter(config);
      save();
    });
    group.add(radio);
  }

  private static native JsArrayInteger delayChoices() /*-{
    return $wnd.spLockOptions ? $wnd.spLockOptions.choices : [];
  }-*/;

  private static native int defaultDelay() /*-{
    return $wnd.spLockOptions.defaultDelay;
  }-*/;

  private static native int timeout() /*-{
    return $wnd.spLockDelay ? $wnd.spLockDelay() : -1;
  }-*/;

  private String duration(int seconds) {
    if (seconds == 0) return msg.immediate();
    return seconds % 60 == 0 ? msg.minutes(seconds / 60) : msg.seconds(seconds);
  }

  private void security() {
    panel.clear();
    heading(msg.authentication());
    if (!BiometricAuthHelper.isSupported()) {
      label(msg.bioUnavailable(), "cfg-note");
      return;
    }
    boolean on = BiometricAuthHelper.isRegistered();
    Button bio = toggle(msg.biometrics(), on);
    label(msg.bioHint(), "cfg-note");
    bio.addClickHandler(e -> {
      bio.setEnabled(false);
      BiometricAuthHelper.changeRegistration(!on, success -> {
        security();
        if (!success) label(msg.unchanged(), "cfg-note").getElement().setAttribute("role", "alert");
      });
    });
    if (!on) return;
    heading(msg.autoLock());
    int seconds = timeout();
    Button lock = toggle(msg.inactivity(), seconds >= 0);
    JsArrayInteger choices = delayChoices();
    lock.setEnabled(choices.length() > 0);
    lock.addClickHandler(e -> changeDelay(seconds >= 0 ? -1 : defaultDelay()));
    if (seconds >= 0) {
      FlowPanel row = new FlowPanel();
      row.setStyleName("cfg-line");
      row.add(new Label(msg.delay()));
      ListBox options = new ListBox();
      options.getElement().setAttribute("aria-label", msg.delay());
      for (int i = 0; i < choices.length(); i++) {
        int value = choices.get(i);
        options.addItem(duration(value), String.valueOf(value));
        if (value == seconds) options.setSelectedIndex(i);
      }
      options.addChangeHandler(e -> changeDelay(Integer.parseInt(options.getSelectedValue())));
      row.add(options);
      panel.add(row);
      label(msg.delayHint(), "cfg-note");
    }
  }

  private void changeDelay(int value) {
    BiometricAuthHelper.loginLocal(success -> {
      if (success) success = storeDelay(value);
      security();
      if (!success) label(msg.unchanged(), "cfg-note").getElement().setAttribute("role", "alert");
    });
  }

  private static native boolean storeDelay(int seconds) /*-{
    try {
      $wnd.localStorage.setItem('spmobile.lockDelay', String(seconds));
      return true;
    } catch (e) { return false; }
  }-*/;

  private static String applicationName() {
    // Read the original string so quotes in a custom name are not JSON-escaped.
    String name = (String) jsinterop.base.Js.asPropertyMap(ResourcesManager.getParams())
        .get("manifest.name");
    return name == null ? Document.get().getTitle() : name;
  }

  private void about() {
    label(applicationName(), "cfg-brand");
    label(ResourcesManager.getParam("build.version"), "cfg-version");
    heading(msg.versions());
    detail("Silverpeas", ResourcesManager.getParam("build.core"));
    if (enabled("update.notification.enabled", true)) {
      Button check = button(msg.checkUpdate(), "cfg-action cfg-refresh");
      Label result = label("", "cfg-note");
      result.getElement().setAttribute("role", "status");
      check.addClickHandler(e -> checkVersion(check.getElement(), result.getElement(),
          msg.checking(), msg.current(), msg.available(), msg.failed()));
    }
    if (enabled("application.share.enabled", true)) {
      heading(msg.share());
      button(msg.qr(), "cfg-action cfg-qr").addClickHandler(e ->
          new ShareApplicationPage(GWT.create(ApplicationMessages.class)).show());
    }
    heading(msg.support());
    button(msg.diagnostics(), "cfg-action cfg-info").addClickHandler(e ->
        new ConfigPage(Section.DIAGNOSTICS, config).show());
  }

  private static native void checkVersion(Element button, Element result, String checking,
      String current, String available, String failed) /*-{
    if (!$wnd.spUpdate || !$wnd.spUpdate.manual) { result.textContent = failed; return; }
    button.disabled = true;
    result.textContent = checking;
    $wnd.spUpdate.manual().then(function(changed) {
      result.textContent = changed ? available : current;
      button.disabled = false;
    }, function() {
      result.textContent = failed;
      button.disabled = false;
    });
  }-*/;

  private void detail(String name, String value) {
    FlowPanel row = new FlowPanel();
    row.setStyleName("cfg-line");
    row.add(new Label(name));
    row.add(new Label(value));
    panel.add(row);
  }

  private void diagnostics() {
    heading(msg.versions());
    detail(applicationName(), ResourcesManager.getParam("build.version"));
    detail("Silverpeas", ResourcesManager.getParam("build.core"));
    detail("GWT", ResourcesManager.getParam("build.gwt"));
    String commit = ResourcesManager.getParam("build.commit");
    detail("Git", commit.substring(0, Math.min(12, commit.length())));
    detail(msg.build(), ResourcesManager.getParam("build.timestamp"));
    heading(msg.device());
    detail(msg.connection(), online() ? msg.online() : msg.offline());
    detail(msg.screen(), com.google.gwt.user.client.Window.getClientWidth() + " × "
        + com.google.gwt.user.client.Window.getClientHeight());
    detail("WebAuthn", BiometricAuthHelper.isSupported() ? msg.supported() : msg.unavailable());
    detail("Service Worker", controlled() ? msg.supported() : msg.unavailable());
  }

  private static native boolean online() /*-{ return $wnd.navigator.onLine; }-*/;
  private static native boolean controlled() /*-{
    return !!($wnd.navigator.serviceWorker && $wnd.navigator.serviceWorker.controller);
  }-*/;
}
