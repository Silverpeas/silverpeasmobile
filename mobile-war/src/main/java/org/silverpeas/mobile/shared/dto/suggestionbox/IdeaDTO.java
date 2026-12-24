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

package org.silverpeas.mobile.shared.dto.suggestionbox;

import jsinterop.annotations.JsPackage;
import jsinterop.annotations.JsType;

public final class IdeaDTO {
  private IdeaDTO() { }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Choice {
    public String id, label;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Listing {
    public String label;
    public boolean writable;
    public Idea[] items;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Idea {
    public String id, title, author, content;
    public boolean pending, validated, canParticipate;
    public int commentCount;
    public double ratingAverage;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Rating {
    public double ratingAverage;
    public int numberOfRaterRatings, raterRatingValue;
  }

  @JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
  public static class Request {
    public String boxId, title, description, threadRootId;
  }
}
