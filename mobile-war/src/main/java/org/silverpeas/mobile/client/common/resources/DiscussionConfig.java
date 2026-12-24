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

package org.silverpeas.mobile.client.common.resources;

/** Parameters supplied by the assembled Silverpeas instance at mobile startup. */
public final class DiscussionConfig {
  private DiscussionConfig() { }

  private static int positive(String key, int fallback) {
    try {
      int value = Integer.parseInt(ResourcesManager.getParam("discussion." + key));
      return value > 0 ? value : fallback;
    } catch (NumberFormatException invalid) {
      return fallback;
    }
  }

  // Older instances may not expose the settings yet.
  public static final int REFRESH_MS = positive("refreshMs", 15000);
  public static final int PRESENCE_MS = positive("presence.refreshMs", REFRESH_MS);
  public static final int LIVE_INITIAL_MS = positive("live.retryInitialMs", 1000);
  public static final int LIVE_MAX_MS = positive("live.retryMaxMs", 30000);
  public static final int TYPING_INTERVAL_MS = positive("typing.intervalMs", 2500);
  public static final int TYPING_IDLE_MS = positive("typing.idleMs", 5000);
  public static final int TYPING_TTL_MS = positive("typing.ttlMs", 8000);
  public static final int READ_VISIBILITY_MS = positive("read.visibilityMs", 1000);
  public static final int READ_RETRY_MS = positive("read.retryMs", 2000);
  public static final int QUOTE_LENGTH = positive("quote.excerptLength", 300);
  public static final int MESSAGE_IDS = positive("limit.messageIds", 100);

  // Without a published input limit, leave validation to the service.
  public static final int TITLE = positive("limit.title", Integer.MAX_VALUE);
  public static final int DESCRIPTION = positive("limit.description", Integer.MAX_VALUE);
  public static final int SEARCH = positive("limit.search", Integer.MAX_VALUE);
  public static final int VOTE_ANSWER = positive("limit.voteAnswer", Integer.MAX_VALUE);
  public static final int VOTE_MIN = positive("limit.voteMinAnswers", 2);
  public static final int VOTE_MAX = positive("limit.voteMaxAnswers", Integer.MAX_VALUE);
}
