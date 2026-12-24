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

package org.silverpeas.mobile.client.apps.discussion.resources;

import com.google.gwt.i18n.client.Messages;

public interface DiscussionMessages extends Messages {
  String title();
  String general();
  String channels();
  String archived();
  String searchChannels();
  String moreResults();
  String noResults();
  String empty();
  String unread();
  String loading();
  String denied();
  String invalid();
  String failure();
  String thread();
  String earlier();
  String noMessages();
  String createThread();
  String quote();
  String cancelQuote();
  String removed();
  String user();
  String send();
  String write();
  String editMessage();
  String deleteMessage();
  String confirmDelete();
  String cancel();
  String save();
  String conflict();
  String participants();
  String publications();
  String sharedFiles();
  String online();
  String offline();
  String noParticipants();
  String noPublications();
  String noFiles();
  String pins();
  String noPins();
  String notifications();
  String notifyChannel();
  String notifyAllMessages();
  String notifyMentions();
  String notifyNone();
  String desktopAlerts();
  String pushHelp();
  String preferencesSaved();

  String typingOne(String names);
  String typingMany(String names);
  String addContent();
  String fileOrImage();
  String event();
  String newEvent();
  String calendar();
  String noCalendar();
  String eventTitle();
  String eventStart();
  String eventEnd();
  String eventZone();
  String eventDescription();
  String invalidEvent();
  String invalidPeriod();
  String visio();
  String newMeeting();
  String meetingTitle();
  String invitees(String count);
  String create();
  String files();
  String view();
  String removeFile();
  String like();
  String unlike();
  String readonly();
  String viewPublication();
  String viewIdea();
  String noVote();
  String noIdea();
  String viewVote();
  String viewEvent();
  String viewContribution();
  String openLink();
}
