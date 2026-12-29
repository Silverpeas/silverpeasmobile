package org.silverpeas.mobile.client.components.base.widgets;

import com.google.gwt.user.client.ui.Composite;
import com.google.gwt.user.client.ui.HTMLPanel;
import org.silverpeas.mobile.client.components.LongPressSelection;
import org.silverpeas.mobile.client.components.base.PageContent;

public class SelectableItem extends Composite {
  private PageContent parent;
  private HTMLPanel container;
  private boolean multiSelection = true;

  public boolean isInSelectionMode() {
    return parent != null && parent.isSelectionMode();
  }

  public void setMultiSelection(boolean multiSelection) {
    this.multiSelection = multiSelection;
  }

  public void setParent(PageContent page) {
    parent = page;
  }

  public void setContainer(HTMLPanel container) {
    this.container = container;
  }

  public boolean isSelected() {
    return container.getElement().hasClassName("selected");
  }

  protected void bindSelection(LongPressSelection.Permission allowed) {
    LongPressSelection.bind(this, parent, allowed, () -> {
      parent.setSelectionMode(true);
      container.addStyleName("selected");
      parent.changeSelectionNumber(1);
    }, () -> {
      if (isInSelectionMode() && allowed.allowed()) toggle();
    });
  }

  private void toggle() {
    if (isSelected()) {
      container.removeStyleName("selected");
      parent.changeSelectionNumber(-1);
    } else if (multiSelection) {
      container.addStyleName("selected");
      parent.changeSelectionNumber(1);
    }
  }
}
