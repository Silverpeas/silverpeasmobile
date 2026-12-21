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

package org.silverpeas.mobile.client.apps.discussion.pages;

import com.google.gwt.event.dom.client.KeyCodes;
import org.silverpeas.mobile.client.common.resources.UiConstants;
import org.silverpeas.mobile.client.common.resources.DiscussionConfig;
import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.safehtml.shared.SafeHtmlUtils;
import com.google.gwt.user.client.Timer;
import org.silverpeas.mobile.client.apps.contacts.pages.ContactPage;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import com.google.gwt.user.client.ui.*;
import elemental2.dom.DomGlobal;
import elemental2.dom.HTMLInputElement;
import elemental2.dom.File;
import elemental2.dom.URL;
import org.silverpeas.mobile.shared.services.rest.ServiceDiscussion;
import jsinterop.base.Js;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.survey.pages.CreateVotePage;
import org.silverpeas.mobile.client.apps.suggestionbox.CreateIdeaPage;
import org.silverpeas.mobile.shared.dto.suggestionbox.IdeaDTO;
import org.silverpeas.mobile.shared.dto.survey.VoteDTO;
import org.silverpeas.mobile.client.components.base.ActionItem;
import org.silverpeas.mobile.client.components.base.widgets.DeleteButton;
import org.silverpeas.mobile.client.components.base.widgets.EditButton;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.*;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

class MessagesPage extends DiscussionPage {
  private final Channel channel;
  private Entry root;
  private String targetId;
  private String threadId;
  private final FlowPanel stream = new FlowPanel();
  private final FlowPanel composer = new FlowPanel();
  private final FlowPanel quotation = new FlowPanel();
  private final Label preview = new Label();
  private final Button cancelQuote = button("×", this::clearQuote);
  private String quotedText = "";
  private final MentionPicker mentions, editMentions;
  private final TextArea body = new TextArea();
  private final FileUpload files = new FileUpload();
  private final FlowPanel selection = new FlowPanel();
  private final List<File> attachments = new ArrayList<>();
  private final List<String> thumbnails = new ArrayList<>();
  private final Button attach = button("", this::toggleAttachments);
  private final FlowPanel attachmentMenu = new FlowPanel();
  private final Button vote = new Button();
  private final Button idea = new Button();
  private final Button video = button("", this::openMeeting);
  private int inviteeCount;
  private boolean checkingVisio;
  private final Button send = button(msg.send(), this::publish);
  private final Button earlier = button(msg.earlier(), () -> history(false));
  private final FlowPanel tools = new FlowPanel();
  private final Map<String, Long> visibleSince = new HashMap<>();
  private int visibilityMs;
  private boolean reporting;
  private long retryAt;
  private final elemental2.dom.EventListener resetVisibility = event -> visibleSince.clear();
  private final Timer scan = new Timer() {
    @Override public void run() {
      reportVisible();
    }
  };
  private final Map<String, String> authors = new HashMap<>();
  private final TreeMap<Long, Entry> entries = new TreeMap<>();
  private long before, cursor, last;
  private String returnMessage;
  private int returnOffset;
  private boolean loading, sending, ready, manager;
  private Entry editing;
  private Entry selected;
  private FlowPanel selectedCard;
  private final EditButton editAction = new EditButton();
  private final DeleteButton deleteAction = new DeleteButton();
  private final FlowPanel editor = new FlowPanel();
  private final TextArea correction = new TextArea();
  private final Button save = button(msg.save(), this::saveEdit);
  private final Button cancel = button(msg.cancel(), this::closeEditor);
  private final Timer timer = new Timer() {
    @Override public void run() {
      if (!DomGlobal.document.hidden && !loading && !sending && ready) {
        refresh();
      }
    }
  };

  private final DiscussionLive live = new DiscussionLive(this, this::refresh);

  MessagesPage(App app, String instance, Channel channel, Entry root) {
    this(app, instance, channel, root, null);
  }

  MessagesPage(App app, String instance, Channel channel, Entry root, String targetId) {
    super(app, instance);
    this.targetId = targetId;
    this.threadId = root == null ? null : root.message.id;
    this.channel = channel;
    this.root = root;
    title((root == null ? "# " : msg.thread() + " · # ") + name(channel));
    content.addStyleName("discussion-chat");
    tools.setStyleName("discussion-tools");
    if (root == null) {
      resources("discussionParticipants", msg.participants(), ChannelResourcesPage.Section.PEOPLE);
      resources("discussionPublications", msg.publications(), ChannelResourcesPage.Section.PUBLICATIONS);
      addActionMenu(new ChannelAction("discussionPins", msg.pins(),
          () -> new PinsPage(getApp(), instance, channel).show()));
      resources("discussionFiles", msg.sharedFiles(), ChannelResourcesPage.Section.FILES);
      addActionMenu(new ChannelAction("discussionNotifications", msg.notifications(),
          () -> new NotificationsPage(getApp(), instance, channel).show()));
    }
    tools.add(earlier);
    tools.setVisible(false);
    content.add(tools);
    stream.setStyleName("discussion-stream");
    content.add(stream);
    configureAction(editAction, "edit-discussion-message", msg.editMessage(), this::startEdit);
    configureAction(deleteAction, "delete-discussion-message", msg.deleteMessage(), this::removeMessage);
    elemental2.dom.HTMLElement panel = Js.uncheckedCast(content.getElement());
    panel.addEventListener("pointerdown", event -> {
      if (attachmentMenu.isVisible() && !attachmentMenu.getElement().isOrHasChild(Js.uncheckedCast(event.target))
          && !attach.getElement().isOrHasChild(Js.uncheckedCast(event.target))) {
        showAttachments(false);
      }
      if (selectedCard != null && !selectedCard.getElement().isOrHasChild(Js.uncheckedCast(event.target))) {
        clearSelection();
      }
    });
    composer.setStyleName("discussion-composer");
    body.setVisibleLines(2);
    body.getElement().setAttribute("placeholder", msg.write());
    body.getElement().setAttribute("aria-label", msg.write());
    files.getElement().setAttribute("accept", "*/*");
    files.getElement().setAttribute("multiple", "multiple");
    files.getElement().setAttribute("aria-label", msg.files());
    quotation.setStyleName("discussion-quotation");
    quotation.setVisible(false);
    cancelQuote.setTitle(msg.cancelQuote());
    cancelQuote.getElement().setAttribute("aria-label", msg.cancelQuote());
    quotation.add(preview);
    quotation.add(cancelQuote);
    composer.add(quotation);
    selection.setStyleName("discussion-selection");
    selection.getElement().setAttribute("aria-live", "polite");
    composer.add(selection);
    files.setVisible(false);
    files.addChangeHandler(event -> {
      HTMLInputElement input = Js.uncheckedCast(files.getElement());
      for (int i = 0; i < input.files.length; i++) {
        attachments.add(input.files.item(i));
      }
      input.value = "";
      renderSelection();
    });
    composer.add(files);
    setupAttachments();
    composerButton(send, "send", msg.send());
    composer.add(attach);
    composer.add(attachmentMenu);
    composer.add(body);
    composer.add(send);
    content.add(live.indicator);
    content.add(composer);
    elemental2.dom.HTMLTextAreaElement area = Js.uncheckedCast(body.getElement());
    area.addEventListener("input", e -> live.input(!body.getText().trim().isEmpty()));
    area.addEventListener("blur", e -> live.input(false));
    editor.setStyleName("discussion-editor");
    editor.add(new Label(msg.editMessage()));
    correction.setVisibleLines(4);
    correction.getElement().setAttribute("aria-label", msg.editMessage());
    editor.add(correction);
    mentions = new MentionPicker(this, channel.id, composer, body);
    editMentions = new MentionPicker(this, channel.id, editor, correction);
    editor.add(cancel);
    editor.add(save);
    editor.setVisible(false);
    content.add(editor);
    if (channel.archived) {
      content.add(new Label(msg.readonly()));
    }
  }

  private void resources(String id, String label, ChannelResourcesPage.Section section) {
    addActionMenu(new ChannelAction(id, label,
        () -> new ChannelResourcesPage(getApp(), instance, channel, section, label).show()));
  }

  private void composerButton(Button button, String icon, String label) {
    actionIcon(button, icon, "");
    button.setStyleName("discussion-" + icon);
    button.getElement().setAttribute("aria-label", label);
    button.setTitle(label);
  }

  private void setupAttachments() {
    composerButton(attach, "plus", msg.addContent());
    attachmentMenu.setStyleName("discussion-attachment-menu");
    Button file = button("", () -> {
      showAttachments(false);
      files.getElement().<com.google.gwt.dom.client.InputElement>cast().click();
    });
    actionIcon(file, "paperclip", msg.fileOrImage());
    video.setHTML("<svg aria-hidden='true' viewBox='0 0 24 24'><rect x='3' y='5' width='12' height='14' rx='2'/>"
        + "<path d='M15 9l6-3v12l-6-3z'/></svg>" + SafeHtmlUtils.htmlEscape(msg.visio()));
    Button eventButton = button("", () -> {
      showAttachments(false);
      new CreateEventPage(getApp(), instance, channel, rootId(), this::invitationCreated).show();
    });
    actionIcon(eventButton, "calendar-plus", msg.event());
    attachmentMenu.add(file);
    attachmentMenu.add(eventButton);
    actionIcon(vote, "vote", msg.viewVote());
    vote.addClickHandler(event -> openVote());
    attachmentMenu.add(vote);
    actionIcon(idea, "bulb", msg.viewIdea());
    idea.addClickHandler(event -> openIdea());
    attachmentMenu.add(idea);
    attachmentMenu.add(video);
    showAttachments(false);
    composer.addDomHandler(event -> {
      if (event.getNativeKeyCode() == KeyCodes.KEY_ESCAPE && attachmentMenu.isVisible()) {
        showAttachments(false);
        attach.setFocus(true);
      }
    }, com.google.gwt.event.dom.client.KeyDownEvent.getType());
  }

  private void showAttachments(boolean show) {
    attachmentMenu.setVisible(show);
    attach.getElement().setAttribute("aria-expanded", Boolean.toString(show));
  }

  private void toggleAttachments() {
    if (attachmentMenu.isVisible()) {
      showAttachments(false);
      return;
    }
    showAttachments(true);
    video.setVisible(false);
    if (checkingVisio || channel.archived || !ready) return;
    checkingVisio = true;
    this.<VisioOptions>call(cb -> service.visioOptions(instance, channel.id, cb), options -> {
      video.setVisible(options.available);
      inviteeCount = options.invitees;
    }, () -> checkingVisio = false, false);
  }

  private void openIdea() {
    showAttachments(false);
    idea.setEnabled(false);
    this.<List<IdeaDTO.Choice>>call(cb -> service.ideaOptions(instance, channel.id, cb), choices -> {
      if (choices.isEmpty()) {
        status.setText(msg.noIdea());
        return;
      }
      String rootId = rootId();
      String label = (rootId == null ? "# " : msg.thread() + " · # ") + name(channel);
      new CreateIdeaPage(choices, label, (request, callback) -> {
        if (rootId != null) request.threadRootId = rootId;
        service.createIdea(instance, channel.id, request, callback);
      }, this::invitationCreated).show();
    }, () -> idea.setEnabled(true));
  }

  private void openVote() {
    showAttachments(false);
    vote.setEnabled(false);
    this.<List<VoteDTO.Choice>>call(cb -> service.voteOptions(instance, channel.id, cb), choices -> {
      if (choices.isEmpty()) {
        status.setText(msg.noVote());
        return;
      }
      String rootId = rootId();
      String label = (rootId == null ? "# " : msg.thread() + " · # ") + name(channel);
      new CreateVotePage(choices, label, (request, callback) -> {
        if (rootId != null) request.threadRootId = rootId;
        service.createVote(instance, channel.id, request, callback);
      }, this::invitationCreated).show();
    }, () -> vote.setEnabled(true));
  }

  private void openMeeting() {
    showAttachments(false);
    new MeetingPage(getApp(), instance, channel, rootId(), inviteeCount, this::invitationCreated).show();
  }

  private void invitationCreated() {
    // Load the newly published invitation when returning to the channel or thread.
    targetId = null;
    returnMessage = null;
  }

  private void releaseThumbnails() {
    for (String url : thumbnails) URL.revokeObjectURL(url);
    thumbnails.clear();
  }

  private void renderSelection() {
    selection.clear();
    releaseThumbnails();
    for (File file : attachments) {
      FlowPanel row = new FlowPanel();
      if (ServiceDiscussion.isImage(file)) {
        String url = URL.createObjectURL(file);
        thumbnails.add(url);
        Image image = new Image(url);
        image.setAltText("");
        row.add(image);
      }
      row.add(new Label(file.name));
      Button remove = button("×", () -> {
        if (sending) return;
        attachments.remove(file);
        renderSelection();
      });
      remove.getElement().setAttribute("aria-label", msg.removeFile() + " " + file.name);
      row.add(remove);
      selection.add(row);
    }
  }

  private String rootId() {
    return threadId;
  }

  @Override void clearData() {
    showAttachments(false);
    checkingVisio = false;
    vote.setEnabled(true);
    idea.setEnabled(true);
    live.close();
    timer.cancel();
    scan.cancel();
    DomGlobal.document.removeEventListener("visibilitychange", resetVisibility);
    DomGlobal.window.removeEventListener("blur", resetVisibility);
    mentions.dismiss();
    visibleSince.clear();
    reporting = false;
    retryAt = 0;
    clearSelection();
    closeEditor();
    entries.clear();
    authors.clear();
    stream.clear();
    ready = false;
    before = 0;
    loading = false;
    composer.setVisible(false);
    tools.setVisible(false);
    earlier.setVisible(false);
  }

  @Override public void hide() {
    rememberPosition();
    clearData();
    super.hide();
  }

  private void rememberPosition() {
    // Keep only a scroll anchor. Access and messages are checked again on return.
    if (ready) {
      int top = stream.getAbsoluteTop();
      for (Widget card : stream) {
        if (card.getAbsoluteTop() + card.getOffsetHeight() > top) {
          returnMessage = card.getElement().getAttribute("data-message-id");
          returnOffset = card.getAbsoluteTop() - top;
          break;
        }
      }
    }
  }

  @Override public void stop() {
    releaseThumbnails();
    attachments.clear();
    clearData();
    super.stop();
  }

  @Override void reload() {
    super.reload();
    clearData();
    busy(false);
    this.<List<Participant>>call(cb -> service.participants(instance, channel.id, cb), people -> {
      for (Participant person : people) {
        authors.put(person.id, person.name);
      }
      MessageBody.prepare(whileActive(() -> history(true)));
    }, () -> {});
  }

  @Override
  protected void onLoad() {
    super.onLoad();
    // Page first attaches content in a hidden panel during its transition.
    if (ready) restorePosition();
  }

  private void restorePosition() {
    if (stream.getElement().getClientHeight() == 0) return;
    if (returnMessage != null) {
      for (Widget card : stream) {
        if (returnMessage.equals(card.getElement().getAttribute("data-message-id"))) {
          stream.getElement().setScrollTop(stream.getElement().getScrollTop()
              + card.getAbsoluteTop() - stream.getAbsoluteTop() - returnOffset);
          returnMessage = null;
          return;
        }
      }
      if (earlier.isVisible() && before > 0) {
        history(false);
        return;
      }
      returnMessage = null;
    }
    stream.getElement().setScrollTop(stream.getElement().getScrollHeight());
  }

  private void history(boolean initial) {
    if (loading) return;
    loading = true;
    earlier.setEnabled(false);
    this.<Page>call(cb -> {
      if (initial && targetId != null) {
        service.context(instance, channel.id, targetId, cb);
      } else {
        service.history(instance, channel.id, rootId(), initial ? 0 : before, cb);
      }
    }, page -> {
      if (initial && targetId != null) {
        threadId = page.messages[0].message.threadRootId;
        title((threadId == null ? "# " : msg.thread() + " · # ") + name(channel));
        if (returnMessage == null) {
          returnMessage = targetId;
          returnOffset = 0;
        }
      }
      before = (long) page.nextBefore;
      earlier.setVisible(page.hasMore);
      tools.setVisible(page.hasMore);
      if (initial) {
        ready = true;
        last = (long) page.lastSequence;
        cursor = (long) page.syncSequence;
        composer.setVisible(!channel.archived);
        visibilityMs = page.readVisibilityMs > 0 ? (int) page.readVisibilityMs : DiscussionConfig.READ_VISIBILITY_MS;
        DomGlobal.document.addEventListener("visibilitychange", resetVisibility);
        DomGlobal.window.addEventListener("blur", resetVisibility);
        scan.scheduleRepeating(Math.min(UiConstants.VISIBILITY_CHECK_MS, visibilityMs));
        live.scope(channel.id, threadId, channel.archived);
        if (targetId == null) {
          live.open();
          timer.scheduleRepeating(DiscussionConfig.REFRESH_MS);
        }
      }
      merge(page, initial, !initial);
      if (returnMessage != null) restorePosition();
    }, this::loaded);
  }

  private void loaded() {
    loading = false;
    earlier.setEnabled(true);
  }

  private void latest() {
    targetId = null;
    returnMessage = null;
    reload();
  }

  private boolean refresh() {
    if (!ready || targetId != null) return true;
    if (loading || reporting || sending || editing != null || selected != null) return false;
    List<String> ids = new ArrayList<>();
    if (root != null) ids.add(root.message.id);
    for (Widget row : stream) {
      if (ids.size() == DiscussionConfig.MESSAGE_IDS) break;
      String id = row.getElement().getAttribute("data-message-id");
      if (visible(row.getElement(), false) && !ids.contains(id)) ids.add(id);
    }
    loading = true;
    this.<Page>call(cb -> service.updates(instance, channel.id, threadId, cursor, ids, cb), page -> {
      cursor = (long) page.syncSequence;
      last = (long) page.lastSequence;
      merge(page, false, false);
      if (cursor < last) refresh();
    }, this::loaded);
    return true;
  }

  private void merge(Page page, boolean initial, boolean prepend) {
    clearSelection();
    manager = page.manager;
    int height = stream.getElement().getScrollHeight();
    int top = stream.getElement().getScrollTop();
    boolean atEnd = height - top - stream.getElement().getClientHeight() < UiConstants.SCROLL_END_MARGIN_PX;
    for (Entry entry : page.messages) {
      if (root != null && root.message.id.equals(entry.message.id)) root = entry;
      else entries.put((long) entry.message.sequence, entry);
    }
    stream.clear();
    if (root != null) stream.add(card(root, true));
    for (Entry entry : entries.values()) {
      boolean parent = entry.message.id.equals(threadId);
      if (parent && root != null) continue;
      if (parent || !entry.message.deleted || entry.replies > 0) stream.add(card(entry, parent));
    }
    status.setText(stream.getWidgetCount() == 0 ? msg.noMessages() : "");
    int newHeight = stream.getElement().getScrollHeight();
    int position = initial || atEnd ? newHeight : top;
    stream.getElement().setScrollTop(prepend ? top + newHeight - height : position);
  }

  void openQuotedAuthor(String quotedChannel, String messageId) {
    if (quotedChannel != null && !quotedChannel.equals(channel.id)) {
      status.setText(msg.denied());
      return;
    }
    if (root != null && messageId.equals(root.message.id)) {
      showAuthor(root.message);
      return;
    }
    for (Entry entry : entries.values()) {
      if (messageId.equals(entry.message.id)) {
        showAuthor(entry.message);
        return;
      }
    }
    this.<Page>call(cb -> service.context(instance, channel.id, messageId, cb), context -> {
      if (context.messages.length > 0 && messageId.equals(context.messages[0].message.id)) {
        showAuthor(context.messages[0].message);
      } else {
        status.setText(msg.denied());
      }
    }, () -> {}, false);
  }

  private void showAuthor(Message message) {
    if (message.deleted || message.creatorId == null || message.creatorId.isEmpty()) {
      status.setText(msg.denied());
      return;
    }
    openProfile(message.creatorId);
  }

  void openProfile(String id) {
    this.<DetailUserDTO>call(cb -> ServicesLocator.getServiceContact().getContact(id, cb),
        user -> {
          ContactPage profile = new ContactPage();
          profile.setPageTitle(SafeHtmlUtils.htmlEscape(user.getFirstName() + " " + user.getLastName()));
          profile.setData(user);
          profile.show();
        }, () -> {}, false);
  }

  void openChannel(String targetInstance, String key) {
    this.<List<Channel>>call(cb -> service.channels(targetInstance, cb), channels -> {
      for (Channel target : channels) {
        if (key.equals(target.id)) {
          new MessagesPage(getApp(), targetInstance, target, null).show();
          return;
        }
      }
      status.setText(msg.denied());
    }, () -> {}, false);
  }

  private FlowPanel card(Entry entry, boolean parent) {
    Message m = entry.message;
    FlowPanel card = new FlowPanel();
    card.setStyleName("discussion-message");
    card.getElement().setAttribute("data-message-id", m.id);
    if (m.id.equals(targetId)) card.addStyleName("discussion-target");
    if (entry.unread) card.addStyleName("unread");
    if (SpMobil.getUser() != null && SpMobil.getUser().getId().equals(m.creatorId)) {
      card.addStyleName("own");
    }
    String author = authors.getOrDefault(m.creatorId, msg.user() + " " + m.creatorId);
    String date = DateTimeFormat.getFormat(DateTimeFormat.PredefinedFormat.DATE_TIME_SHORT)
        .format(new Date((long) m.createdAt));
    Label meta = new Label((m.pinned ? "📌 " : "") + author + " · " + date);
    meta.setStyleName("discussion-meta");
    card.add(meta);
    String text = m.body == null ? "" : m.body;
    Widget message = m.deleted ? new Label(msg.removed()) : new MessageBody(text, this);
    card.add(message);
    if (!m.deleted) {
      for (Attachment file : entry.images) addFile(card, file, true);
      for (Attachment file : entry.files) addFile(card, file, false);
    }
    FlowPanel actions = new FlowPanel();
    actions.setStyleName("discussion-actions");
    if (!parent && !m.deleted && !channel.archived) {
      Button like = new Button();
      showLikes(like, entry.likes);
      like.addClickHandler(event -> {
        like.setEnabled(false);
        this.<Likes>call(cb -> service.like(instance, m.id, !entry.likes.liked, cb), result -> {
          entry.likes = result;
          showLikes(like, result);
        }, () -> like.setEnabled(true));
      });
      actions.add(like);
    }
    if (!m.deleted && !channel.archived) {
      Button cite = button(msg.quote(), () -> quote(m, author, message, entry));
      actionIcon(cite, "quote", msg.quote());
      actions.add(cite);
    }
    if (threadId == null && (entry.replies > 0 || !channel.archived && !m.deleted)) {
      String label = entry.replies == 0 ? msg.createThread() : msg.thread() + " (" + (int) entry.replies + ")";
      Button replies = button(label,
          () -> new MessagesPage(getApp(), instance, channel, entry).show());
      if (entry.unreadReplies > 0) replies.addStyleName("unread");
      actionIcon(replies, "reply", label);
      actions.add(replies);
    }
    if (!m.deleted && !channel.archived && (manager ||
        (SpMobil.getUser() != null && SpMobil.getUser().getId().equals(m.creatorId)))) {
      card.addStyleName("discussion-manageable");
      card.getElement().setTabIndex(0);
      card.getElement().setAttribute("aria-keyshortcuts", "Shift+F10");
      onHold(card.getElement(), () -> select(entry, card), this::clearSelection);
    }
    if (actions.getWidgetCount() > 0) card.add(actions);
    return card;
  }

  private void configureAction(ActionItem action, String id, String label,
      java.util.function.Consumer<Entry> handler) {
    action.setId(id);
    action.setTitle(label);
    action.getElement().getElementsByTagName("a").getItem(0).setAttribute("aria-label", label);
    action.setCallback(() -> {
      Entry entry = selected;
      clearSelection();
      if (entry != null) handler.accept(entry);
    });
  }

  private void select(Entry entry, FlowPanel card) {
    if (!ready || sending || loading || editing != null) return;
    if (selected == entry) {
      clearSelection();
      return;
    }
    clearSelection();
    setSelectionMode(true);
    selected = entry;
    selectedCard = card;
    card.addStyleName("selected");
    card.getElement().setAttribute("aria-current", "true");
    addActionShortcut(editAction);
    addActionShortcut(deleteAction);
  }

  private void clearSelection() {
    if (selected == null) return;
    selectedCard.removeStyleName("selected");
    selectedCard.getElement().removeAttribute("aria-current");
    selectedCard = null;
    selected = null;
    setSelectionMode(false);
    removeActionShortcut(editAction);
    removeActionShortcut(deleteAction);
  }

  private static native void onHold(com.google.gwt.dom.client.Element card, Runnable action,
      Runnable deselect) /*-{
    var timer, x, y;
    var clear = $entry(function() { deselect.@java.lang.Runnable::run()(); });
    function cancel() {
      $wnd.clearTimeout(timer);
      timer = null;
    }
    var open = $entry(function() {
      cancel();
      if (card.isConnected && !$doc.hidden) action.@java.lang.Runnable::run()();
    });
    function interactive(e) {
      return e.target.closest('button,a,input,textarea,select,video,audio');
    }
    card.addEventListener('pointerdown', function(e) {
      cancel();
      if (!e.isPrimary || e.button !== 0 || interactive(e)) return;
      x = e.clientX;
      y = e.clientY;
      card.setPointerCapture(e.pointerId);
      timer = $wnd.setTimeout(open, @org.silverpeas.mobile.client.common.resources.UiConstants::LONG_PRESS_MS);
    });
    card.addEventListener('pointermove', function(e) {
      var tolerance = @org.silverpeas.mobile.client.common.resources.UiConstants::TOUCH_SLOP_PX;
      if (timer && (Math.abs(e.clientX - x) > tolerance || Math.abs(e.clientY - y) > tolerance)) cancel();
    });
    card.addEventListener('pointerup', function() {
      if (timer && card.classList.contains('selected')) clear();
      cancel();
    });
    ['pointercancel', 'lostpointercapture'].forEach(function(type) {
      card.addEventListener(type, cancel);
    });
    card.addEventListener('contextmenu', function(e) {
      if (!interactive(e) && e.pointerType !== 'mouse') e.preventDefault();
    });
    card.addEventListener('keydown', function(e) {
      if (e.key === 'Escape') clear();
      if (e.target === card && (e.key === 'ContextMenu' || (e.shiftKey && e.key === 'F10'))) {
        e.preventDefault();
        open();
      }
    });
  }-*/;

  private void showLikes(Button button, Likes likes) {
    String label = likes.liked ? msg.unlike() : msg.like();
    button.setTitle(label);
    button.getElement().setAttribute("aria-label", label + " (" + (int) likes.count + ")");
    actionIcon(button, "thumb-up", String.valueOf((int) likes.count));
    button.getElement().setAttribute("aria-pressed", String.valueOf(likes.liked));
  }

  private void quote(Message message, String author, Widget rendered, Entry entry) {
    if (sending || editing != null || !ready) return;
    String excerpt = rendered.getElement().getInnerText().trim();
    if (excerpt.isEmpty()) {
      List<String> names = new ArrayList<>();
      for (Attachment file : entry.files) names.add(file.name);
      for (Attachment file : entry.images) names.add(file.name);
      excerpt = String.join(" · ", names);
    }
    if (excerpt.isEmpty()) return;
    excerpt = shorten(excerpt);
    String url = DomGlobal.location.origin + "/silverpeas/Rdiscussion/" + instance
        + "/messages/" + com.google.gwt.http.client.URL.encodePathSegment(message.id);
    quotedText = "> [" + plainMarkdown(author) + "](" + url + ")\n>\n> "
        + plainMarkdown(excerpt).replace("\n", "\n> ") + "\n\n";
    preview.setText(author + " · " + excerpt);
    quotation.setVisible(true);
    body.setFocus(true);
    body.setCursorPos(body.getText().length());
  }

  private static native String shorten(String text) /*-{
    var chars = $wnd.Array.from(text);
    var limit = @org.silverpeas.mobile.client.common.resources.DiscussionConfig::QUOTE_LENGTH;
    return chars.length > limit ? chars.slice(0, limit).join('') + '…' : text;
  }-*/;

  private static native String plainMarkdown(String text) /*-{
    return $wnd.SilverpeasMarkdown ? $wnd.SilverpeasMarkdown.fromPlainText(text)
        : text.replace(/([\\`*_{}\[\]()#+.!>~|-])/g, '\\$1');
  }-*/;

  private void clearQuote() {
    quotedText = "";
    preview.setText("");
    quotation.setVisible(false);
  }

  private void startEdit(Entry entry) {
    if (sending || editing != null || !ready) return;
    editing = entry;
    mentions.dismiss();
    editMentions.reset(entry.message.body == null ? "" : entry.message.body);
    composer.setVisible(false);
    editor.setVisible(true);
    correction.setFocus(true);
  }

  private void closeEditor() {
    editing = null;
    editMentions.reset("");
    editor.setVisible(false);
    composer.setVisible(ready && !channel.archived);
  }

  private void saveEdit() {
    if (sending || editing == null) return;
    String text = editMentions.encoded();
    if (text.trim().isEmpty() && editing.files.length == 0 && editing.images.length == 0) {
      status.setText(msg.invalid());
      return;
    }
    Message message = editing.message;
    busy(true);
    this.<Void>call(cb -> service.edit(instance, message.id, (long) message.version, text, cb),
        ignored -> changed(message), () -> busy(false));
  }

  private void removeMessage(Entry entry) {
    if (sending || editing != null || !ready ||
        !com.google.gwt.user.client.Window.confirm(msg.confirmDelete())) return;
    Message message = entry.message;
    busy(true);
    this.<Void>call(cb -> service.remove(instance, message.id, (long) message.version, cb),
        ignored -> {
          if (message.id.equals(targetId)) latest();
          else changed(message);
        }, () -> busy(false));
  }

  private void changed(Message message) {
    if (root != null && root.message.id.equals(message.id)) {
      back();
      return;
    }
    rememberPosition();
    reload();
  }

  private void busy(boolean value) {
    save.setEnabled(!value);
    cancel.setEnabled(!value);
    correction.setEnabled(!value);
    sending = value;
    cancelQuote.setEnabled(!value);
    send.setEnabled(!value);
    attach.setEnabled(!value);
    files.setEnabled(!value);
    body.setEnabled(!value);
  }

  private void publish() {
    if (!ready || sending || channel.archived ||
        (body.getText().trim().isEmpty() && attachments.isEmpty())) return;
    busy(true);
    live.input(false);
    this.<Void>call(cb -> service.publish(instance, channel.id, rootId(), quotedText + mentions.encoded(), attachments, cb),
        ignored -> {
          clearQuote();
          mentions.reset("");
          attachments.clear();
          renderSelection();
          latest();
        }, () -> busy(false));
  }

  // Same visible-height threshold as the desktop Discussion reader.
  private static native boolean visible(com.google.gwt.dom.client.Element row, boolean reading) /*-{
    var stream = row.parentElement.getBoundingClientRect();
    var box = row.getBoundingClientRect();
    var top = Math.max(0, stream.top);
    var bottom = Math.min($wnd.innerHeight, stream.bottom);
    var height = Math.min(box.bottom, bottom) - Math.max(box.top, top);
    return box.width > 0 && box.right > 0 && box.left < $wnd.innerWidth && height > 0 &&
        (!reading || height >= Math.min(box.height, @org.silverpeas.mobile.client.common.resources.UiConstants::READ_VISIBLE_PX,
            (bottom - top) * @org.silverpeas.mobile.client.common.resources.UiConstants::READ_VISIBLE_RATIO));
  }-*/;

  private void reportVisible() {
    if (!ready || !isVisible() || DomGlobal.document.hidden || !DomGlobal.document.hasFocus()
        || selected != null || editing != null) {
      visibleSince.clear();
      return;
    }
    long now = System.currentTimeMillis();
    List<String> batch = new ArrayList<>();
    Map<String, Long> current = new HashMap<>();
    for (Widget row : stream) {
      if (!row.getElement().hasClassName("unread") || !visible(row.getElement(), true)) continue;
      String id = row.getElement().getAttribute("data-message-id");
      long start = visibleSince.getOrDefault(id, now);
      current.put(id, start);
      if (now - start >= visibilityMs && batch.size() < DiscussionConfig.MESSAGE_IDS) batch.add(id);
    }
    visibleSince.clear();
    visibleSince.putAll(current);
    if (batch.isEmpty() || reporting || loading || now < retryAt) return;
    reporting = true;
    this.<Void>call(cb -> service.visible(instance, channel.id, batch, cb), ignored -> {
      retryAt = 0;
      if (root != null && batch.contains(root.message.id)) root.unread = false;
      for (Entry entry : entries.values()) {
        if (batch.contains(entry.message.id)) entry.unread = false;
      }
      for (Widget row : stream) {
        if (batch.contains(row.getElement().getAttribute("data-message-id"))) {
          row.removeStyleName("unread");
        }
      }
    }, () -> {
      reporting = false;
      retryAt = System.currentTimeMillis() + DiscussionConfig.READ_RETRY_MS;
    });
  }
}
