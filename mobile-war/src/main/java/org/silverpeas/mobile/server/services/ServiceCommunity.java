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

package org.silverpeas.mobile.server.services;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.silverpeas.components.community.CommunityComponentSettings;
import org.silverpeas.components.community.model.CommunityOfUsers;
import org.silverpeas.components.community.model.MembershipStatus;
import org.silverpeas.components.community.notification.user.MembershipLeaveUserNotificationBuilder;
import org.silverpeas.components.community.notification.user.MembershipRequestUserNotificationBuilder;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.SilverpeasRole;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.kernel.util.StringUtil;
import org.silverpeas.mobile.server.services.helpers.AllowedSpaces;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

@WebService
@Authorized
@Path(ServiceCommunity.PATH + "/{id}")
@Produces(MediaType.APPLICATION_JSON)
public class ServiceCommunity extends AbstractRestWebService {
  static final String PATH = "mobile/community";

  @PathParam("id")
  private String id;

  @Override
  public String getComponentId() {
    return id;
  }

  @Override
  protected String getResourceBasePath() {
    return PATH;
  }

  private CommunityOfUsers community() throws Exception {
    if (getUser().isAnonymous()) throw new ForbiddenException();
    var community = CommunityOfUsers.getByComponentInstanceId(id).orElseThrow(NotFoundException::new);
    var admin = Administration.get();
    var space = community.getSpaceId();
    var allowed = new AllowedSpaces(getSettings().getString("spaces.allowed", ""),
        getSettings().getString("spaces.excluded", ""));
    if (!allowed.allows(space, key -> admin.getSpaceInstById("WA" +
        AllowedSpaces.normalizeId(key)).getDomainFatherId()) ||
        !Arrays.asList(admin.getAvailCompoIds(space, getUser().getId())).contains(id) ||
        !ServiceNavigation.isSupportedApp(admin.getComponentInstLight(id))) {
      throw new ForbiddenException();
    }
    return community;
  }

  private String status(CommunityOfUsers community) {
    if (community.isMember(getUser())) return MembershipStatus.COMMITTED.name();
    return community.getMembershipsProvider().get(getUser())
        .filter(m -> m.getStatus() == MembershipStatus.PENDING)
        .map(m -> m.getStatus().name()).orElse("NONE");
  }

  @GET
  public Map<String, Object> details() throws Exception {
    var community = community();
    var result = new HashMap<String, Object>();
    result.put("spaceId", community.getSpaceId());
    result.put("status", status(community));
    result.put("presentation", community.getSpacePresentationContent().getRenderer().renderView());
    if (community.getCharterURL() != null) {
      result.put("charter", community.getCharterURL().toExternalForm());
    }
    if (canLeave(community)) {
      result.put("reasons", CommunityComponentSettings.getLeaveReasons(
          getUser().getUserPreferences().getLanguage()));
    }
    return result;
  }

  private boolean canLeave(CommunityOfUsers community) {
    return community.isMember(getUser()) && community.getUserRoles(getUser()).stream()
        .anyMatch(role -> role.isGreaterThanOrEquals(SilverpeasRole.READER));
  }

  public static class Join {
    public String charter;
  }

  @POST
  @Path("join")
  @Consumes(MediaType.APPLICATION_JSON)
  public void join(Join request) throws Exception {
    var community = community();
    if (!"NONE".equals(status(community))) return;
    if (community.getCharterURL() != null && (request == null ||
        !community.getCharterURL().toExternalForm().equals(request.charter))) {
      throw new BadRequestException();
    }
    var org = OrganizationController.get();
    if (StringUtil.getBooleanValue(org.getComponentParameterValue(id, "validateNewMember"))) {
      community.addAsAPendingMember(getUser());
      MembershipRequestUserNotificationBuilder.about(community).newRequestFrom(getUser()).build().send();
    } else {
      var role = SilverpeasRole.fromString(org.getComponentParameterValue(id, "defaultMemberRole"));
      community.addAsMember(getUser(), role);
    }
  }

  public static class Leave {
    public Integer reason;
    public String message;
    public boolean contactInFuture;
  }

  @POST
  @Path("leave")
  @Consumes(MediaType.APPLICATION_JSON)
  public void leave(Leave request) throws Exception {
    var community = community();
    if (!canLeave(community)) throw new ForbiddenException();
    var reasons = CommunityComponentSettings.getLeaveReasons(getUser().getUserPreferences().getLanguage());
    if (request == null || request.reason == null || request.reason < 0 ||
        request.reason >= reasons.size()) throw new BadRequestException();
    community.removeMembership(getUser());
    MembershipLeaveUserNotificationBuilder.about(community).memberLeavingIs(getUser())
        .withReason(request.reason).andMessage(request.message)
        .andContactInFuture(request.contactInFuture).build().send();
  }
}
