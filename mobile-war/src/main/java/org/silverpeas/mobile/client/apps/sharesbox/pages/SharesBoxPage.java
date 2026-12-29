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

package org.silverpeas.mobile.client.apps.sharesbox.pages;

import org.silverpeas.mobile.client.components.SearchField;
import com.google.gwt.core.client.GWT;
import com.google.gwt.event.dom.client.ContextMenuEvent;
import com.google.gwt.user.client.Timer;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.sharesbox.TicketLink;
import org.silverpeas.mobile.client.apps.sharesbox.events.app.DeleteSharesEvent;
import org.silverpeas.mobile.client.apps.sharesbox.events.pages.*;
import org.silverpeas.mobile.client.apps.sharesbox.resources.ShareDefaults;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;
import java.util.*;

public class SharesBoxPage extends ShareView implements SharesBoxPagesEventHandler {
  private static final ShareDefaults defaults = GWT.create(ShareDefaults.class);
  private final List<TicketDTO> tickets = new ArrayList<>();
  private final List<TicketDTO> matches = new ArrayList<>();
  private final Set<TicketDTO> selected = new LinkedHashSet<>();
  private final FlowPanel list = panel("sb-list");
  private final TextBox query = new TextBox();
  private final Button[] tabs = {new Button(), new Button(), new Button()};
  private final FlowPanel filters = panel("nb-filters sb-filters");
  private final Button toggle = new Button();
  private final Button current = new Button();
  private final Map<ShareFilter, Button> choices = new LinkedHashMap<>();
  private final int days = positiveSetting("shares.box.expiry.days", defaults.expiryDays());
  private ShareFilter criterion;
  private int tab;

  public SharesBoxPage() {
    setPageTitle(msg.title());
    FlowPanel tools = panel("nb-tools");
    query.getElement().setAttribute("placeholder", msg.search());
    query.getElement().setAttribute("aria-label", msg.search());
    query.getElement().setAttribute("type", "search");
    elemental2.dom.Element input = jsinterop.base.Js.uncheckedCast(query.getElement());
    input.addEventListener("input", e -> render());
    tools.add(SearchField.wrap(query));
    toggle.setStyleName("nb-filter");
    toggle.getElement().setAttribute("aria-label", msg.filters());
    toggle.addClickHandler(e -> expand(!filters.isVisible()));
    tools.add(toggle);
    body.add(tools);
    for (ShareFilter option : ShareFilter.values()) {
      Button choice = new Button();
      choice.addClickHandler(e -> choose(criterion == option ? null : option));
      choices.put(option, choice);
      filters.add(choice);
    }
    expand(false);
    body.add(filters);
    current.setStyleName("sb-current");
    current.setVisible(false);
    current.addClickHandler(e -> choose(null));
    body.add(current);
    FlowPanel bar = panel("nb-tabs");
    for (int i = 0; i < tabs.length; i++) {
      int index = i;
      tabs[i].addClickHandler(e -> {
        tab = index;
        render();
      });
      bar.add(tabs[i]);
    }
    body.add(bar);
    body.add(list);
    EventBus.getInstance().addHandler(AbstractSharesBoxPagesEvent.TYPE, this);
  }

  private void expand(boolean open) {
    filters.setVisible(open);
    toggle.getElement().setAttribute("aria-expanded", String.valueOf(open));
  }

  private String title(ShareFilter option) {
    switch (option) {
      case NEVER_DOWNLOADED: return msg.neverDownloaded();
      case EXPIRING: return days == 1 ? msg.nextDay() : msg.expiring(String.valueOf(days));
      case EXHAUSTED: return msg.exhausted();
      case PROTECTED: return msg.protectedShares();
      default: throw new IllegalArgumentException();
    }
  }

  private void choose(ShareFilter option) {
    criterion = option;
    tab = 0;
    expand(false);
    render();
  }

  public void showFailure() {
    body.clear();
    body.add(label(msg.loadFailed(), "nb-empty"));
  }

  public void setData(List<TicketDTO> data) {
    tickets.clear();
    tickets.addAll(data);
    selected.clear();
    render();
  }

  private void render() {
    matches.clear();
    list.clear();
    int active = 0, total = 0;
    long now = System.currentTimeMillis();
    int[] countsByFilter = new int[choices.size()];
    String search = query.getText().trim().toLowerCase();
    for (TicketDTO ticket : tickets) {
      if (!name(ticket).toLowerCase().contains(search)) continue;
      boolean valid = TicketLink.isActive(ticket);
      boolean include = criterion == null;
      for (ShareFilter option : choices.keySet()) {
        if (option.matches(ticket, valid, now, days)) {
          countsByFilter[option.ordinal()]++;
          if (criterion == option) include = true;
        }
      }
      if (!include) continue;
      total++;
      if (valid) active++;
      if (tab != 0 && (tab == 1) != valid) continue;
      matches.add(ticket);
      list.add(new Row(ticket));
    }
    for (ShareFilter option : choices.keySet()) {
      Button choice = choices.get(option);
      choice.setText(title(option) + " (" + countsByFilter[option.ordinal()] + ")");
      choice.getElement().setAttribute("aria-pressed", String.valueOf(criterion == option));
    }
    toggle.setStyleName("nb-active", criterion != null);
    current.setVisible(criterion != null);
    if (criterion != null) {
      current.setText(title(criterion));
      current.getElement().setAttribute("aria-label", msg.removeFilter(title(criterion)));
    }
    if (matches.isEmpty()) list.add(label(tickets.isEmpty() ? msg.none() : msg.noMatch(), "nb-empty"));
    String[] titles = {msg.all(), msg.activeTab(), msg.inactiveTab()};
    int[] counts = {total, active, total - active};
    for (int i = 0; i < tabs.length; i++) {
      tabs[i].setText(titles[i] + " (" + counts[i] + ")");
      tabs[i].setStyleName("nb-active", i == tab);
      tabs[i].getElement().setAttribute("aria-pressed", String.valueOf(i == tab));
    }
    if (isVisible()) header();
  }

  private void header() {
    boolean choosing = !selected.isEmpty();
    setSelectionMode(choosing);
    resetPageActions();
    SpMobil.getMainPage().getHeader().closeMenuQVF();
    SpMobil.getMainPage().getHeader().setSelectionLabel(choosing ? msg.cancel() : null);
    query.setEnabled(!choosing);
    toggle.setEnabled(!choosing);
    current.setEnabled(!choosing);
    if (choosing) expand(false);
    for (Button button : tabs) button.setEnabled(!choosing);
    int size = selected.size();
    setPageTitle(!choosing ? msg.title() : size == 1 ? msg.one() : msg.selected(String.valueOf(size)));
    if (size < matches.size()) addActionMenu(new MenuAction("shares-all", msg.selectAll(), () -> {
      selected.addAll(matches);
      render();
    }));
    if (choosing) {
      addActionMenu(new MenuAction("shares-delete", msg.deleteSelected(), () ->
          confirm(new ArrayList<>(selected), msg.deleteConfirmation())).asDestructive());
    } else {
      List<TicketDTO> outdated = new ArrayList<>();
      for (TicketDTO t : matches) if (expired(t)) outdated.add(t);
      if (!outdated.isEmpty()) addActionMenu(new MenuAction("shares-expired", msg.deleteExpired(),
          () -> confirm(outdated, msg.confirmExpired(String.valueOf(outdated.size())))).asDestructive());
    }
  }

  private void confirm(List<TicketDTO> items, String question) {
    Snackbar.showConfirmation(question, () -> {
      if (!isVisible() || !matches.containsAll(items)) return;
      DeleteSharesEvent event = new DeleteSharesEvent();
      event.setSelection(items);
      EventBus.getInstance().fireEvent(event);
    }, null, false);
  }

  @Override public void onSharesDeleted(SharesDeletedEvent event) {
    Set<String> removed = new HashSet<>();
    for (TicketDTO t : event.getShares()) removed.add(t.getToken());
    tickets.removeIf(t -> removed.contains(t.getToken()));
    selected.clear();
    render();
  }

  private final class Row extends FocusPanel {
    private final TicketDTO item;
    private boolean held;
    private final Timer press = new Timer() {
      @Override public void run() {
        if (!isAttached() || !SharesBoxPage.this.isVisible()) return;
        held = true;
        toggle();
      }
    };

    Row(TicketDTO m) {
      item = m;
      setStyleName("nb-row");
      getElement().setAttribute("role", "button");
      setWidget(summary(m, true));
      mark();
      addDomHandler(e -> e.preventDefault(), ContextMenuEvent.getType());
      addTouchStartHandler(e -> {
        held = false;
        press.cancel();
        if (e.getTouches().length() == 1 && !isSelectionMode()) press.schedule(positiveSetting("shares.box.selection.delay", defaults.selectionDelay()));
      });
      addTouchMoveHandler(e -> press.cancel());
      addTouchCancelHandler(e -> press.cancel());
      addTouchEndHandler(e -> {
        press.cancel();
        if (held) e.preventDefault();
      });
      addMouseDownHandler(e -> held = false);
      addClickHandler(e -> {
        if (!held) activate();
        held = false;
      });
      addKeyDownHandler(e -> {
        if (e.getNativeKeyCode() == 13 || e.getNativeKeyCode() == 32) {
          e.preventDefault();
          activate();
        }
      });
    }

    private void activate() {
      if (isSelectionMode()) toggle();
      else {
        SharePage page = new SharePage();
        page.setData(item, SharesBoxPage.this::render);
        page.show();
      }
    }

    private void mark() {
      setStyleName("nb-selected", selected.contains(item));
      getElement().setAttribute("aria-pressed", String.valueOf(selected.contains(item)));
    }

    private void toggle() {
      if (!selected.remove(item)) selected.add(item);
      mark();
      header();
    }

    @Override protected void onUnload() {
      press.cancel();
      super.onUnload();
    }
  }

  private static int positiveSetting(String key, int fallback) {
    try {
      int value = Integer.parseInt(ResourcesManager.getParam(key));
      if (value > 0) return value;
    } catch (NumberFormatException ignored) { }
    return fallback;
  }

  @Override public boolean canLeave() {
    if (selected.isEmpty()) return true;
    selected.clear();
    render();
    return false;
  }

  @Override public void setVisible(boolean visible) {
    super.setVisible(visible);
    if (visible && isVisible()) header();
  }

  @Override public void stop() {
    super.stop();
    EventBus.getInstance().removeHandler(AbstractSharesBoxPagesEvent.TYPE, this);
  }
}
