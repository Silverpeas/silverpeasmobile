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

package org.silverpeas.mobile.shared.dto.discussion;

import jsinterop.annotations.JsPackage;
import jsinterop.annotations.JsType;

/** JSON views of the Discussion REST representations. */
public final class DiscussionDTO {
  private DiscussionDTO() { }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class EventOptions {
    public CalendarChoice[] calendars;
    public int inviteCount;
    public EventDefaults defaults;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class CalendarChoice {
    public String id, label;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class EventDefaults {
    public String start, end, zone;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class EventRequest {
    public String calendarId, title, description, start, end, threadRootId;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class VisioOptions {
    public boolean available;
    public int invitees;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Preferences {
    public String mode;
    public boolean desktop;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Channel {
    public String id, conversationId, name, description;
    public boolean archived;
    public double unread, mentions;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Publication {
    public String id, title;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Participant {
    public String id, name, avatar;
    public boolean connected;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Attachment {
    public String id, name, url, language;
    public boolean viewable;
    public FileMetadata metadata;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class FileMetadata {
    public String language;
    public FileCapabilities capabilities;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class FileCapabilities {
    public boolean viewable;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Pin {
    public String id, author, excerpt;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Message {
    public String id, conversationId, creatorId, body, threadRootId;
    public double createdAt, sequence, version;
    public boolean deleted, pinned;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Likes {
    public boolean liked;
    public double count;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Entry {
    public Message message;
    public Likes likes;
    public double replies, unreadReplies;
    public boolean unread;
    public Attachment[] files, images;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Results {
    public Message[] messages;
    public double nextOffset;
    public boolean hasMore;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Page {
    public Entry[] messages;
    public double nextBefore, lastSequence, syncSequence, readVisibilityMs;
    public boolean hasMore, manager;
  }
}
