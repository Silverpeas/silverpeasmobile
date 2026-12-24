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

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.index.search.model.QueryDescription;
import org.silverpeas.core.index.search.model.SearchResult;
import org.silverpeas.core.search.SearchService;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.navigation.Apps;
import org.silverpeas.mobile.shared.dto.search.ResultDTO;

import java.util.ArrayList;
import java.util.List;

@WebService
@Authorized
@Path(ServiceSearch.PATH)
public class ServiceSearch extends AbstractRestWebService {

  private final String ALL_SPACES = "*";
  private final String ALL_COMPONENTS = "*";

  static final String PATH = "mobile/search";


  @GET
  @Produces(MediaType.APPLICATION_JSON)
  @Path("{query}")
  public List<ResultDTO> search(@PathParam("query") String query) throws Exception {
    return search(query, null, null);
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public List<ResultDTO> search(@QueryParam("query") String query,
      @QueryParam("spaceId") String spaceId, @QueryParam("axisValues") String axisValues)
      throws Exception {
    boolean filtered = axisValues != null && !axisValues.isBlank();
    if (filtered && (axisValues.length() > 4096 ||
        !axisValues.matches("[0-9]{1,9}:(?:/[0-9]+)+/(?:,[0-9]{1,9}:(?:/[0-9]+)+/)*"))) {
      throw new BadRequestException();
    }
    if ((query == null || query.isBlank()) && !filtered) {
      return List.of();
    }
    List<ResultDTO> results = new ArrayList<>();

    QueryDescription q = new QueryDescription(query);
    if (filtered) {
      q.setTaxonomyPosition(axisValues);
    }
    q.setSearchingUser(getUser().getId());
    q.setRequestedLanguage(getUser().getUserPreferences().getLanguage());
    q.setAdminScope(getUser().isAccessAdmin());
    if (spaceId == null || spaceId.isEmpty()) {
      if (!filtered) {
        q.addComponent("Spaces");
        q.addComponent("Components");
      }
      buildSpaceComponentAvailableForUser(q, ALL_SPACES, ALL_COMPONENTS);
    } else {
      if (!spaceId.matches("(?:WA)?[0-9]+")) {
        throw new BadRequestException();
      }
      String scope = spaceId.startsWith("WA") ? spaceId : "WA" + spaceId;
      if (!getAdministration().isSpaceAvailable(getUser().getId(), scope)) {
        throw new ForbiddenException();
      }
      buildSpaceComponentAvailableForUser(q, scope, ALL_COMPONENTS);
    }
    if (q.getWhereToSearch().isEmpty()) {
      return List.of();
    }
    for (SearchResult result : SearchService.get().search(q)) {

      if (result.getType().equals(ContentsTypes.Photo.toString()) ||
          result.getType().equals(ContentsTypes.Sound.toString()) ||
          result.getType().equals(ContentsTypes.Video.toString()) ||
          result.getType().equals(ContentsTypes.Streaming.toString()) ||
          result.getType().equals(ContentsTypes.Publication.toString()) ||
          result.getType().contains(ContentsTypes.Attachment.toString()) ||
          result.getType().equals(ContentsTypes.Classified.toString()) ||
          result.getType().equals(ContentsTypes.Node.toString()) ||
          result.getType().equals(ContentsTypes.QuestionContainer.toString()) ||
          result.getType().equals(ContentsTypes.Component.toString()) ||
          result.getType().equals(ContentsTypes.Space.toString())) {
        String title = result.getName(getUser().getUserPreferences().getLanguage());
        if (title != null && title.contains("wysiwyg") == false) {
          ResultDTO entry = new ResultDTO();

          if (result.getType().contains(ContentsTypes.Attachment.toString())) {
            entry.setType(ContentsTypes.Attachment.toString());
            String attachmentId = result.getType().replace("Attachment", "");
            attachmentId =
                attachmentId.replace("_" + getUser().getUserPreferences().getLanguage(), "");
            entry.setAttachmentId(attachmentId);
          } else if (result.getType().equals(ContentsTypes.Node.toString())) {
            if (result.getInstanceId().startsWith(Apps.kmelia.toString())) {
              entry.setType(ContentsTypes.Folder.name());
            } else if (result.getInstanceId().startsWith(Apps.gallery.toString())) {
              entry.setType(ContentsTypes.Album.name());
            }
          } else {
            entry.setType(result.getType());
          }
          entry.setId(result.getId());
          entry.setTitle(title);
          if (result.getType().equals(ContentsTypes.Component.name())) {
            entry.setComponentId(result.getId());
          } else {
            entry.setComponentId(result.getInstanceId());
          }
          results.add(entry);
        }
      }
    }

    return results;
  }

  private void buildSpaceComponentAvailableForUser(QueryDescription queryDescription,
      String spaceId, String componentId) throws Exception {

    if (spaceId == null || spaceId.length() == 0) {
      spaceId = ALL_SPACES;
    }
    if (componentId == null || componentId.length() == 0) {
      componentId = ALL_COMPONENTS;
    }

    if (spaceId.equals(ALL_SPACES)) {
      //No restriction on spaces.
      String[] allowedSpaceIds = getAdministration().getAllSpaceIds(getUser().getId());

      for (String allowedSpaceId : allowedSpaceIds) {
        buildSpaceComponentAvailableForUser(queryDescription, (String) allowedSpaceId,
            ALL_COMPONENTS);
      }
    } else {
      //The search is restricted to one given space
      if (componentId.equals(ALL_COMPONENTS)) {
        //No restriction on components of the selected space
        //First, we get all available components on this space
        String[] allowedComponentIds =
            getAdministration().getAvailCompoIds(spaceId, getUser().getId());
        for (String allowedComponentId : allowedComponentIds) {
          buildSpaceComponentAvailableForUser(queryDescription, spaceId, allowedComponentId);
        }

        //Second, we recurse on each sub space of this space
        String[] subSpaceIds =
            getAdministration().getAllowedSubSpaceIds(getUser().getId(), spaceId);
        if (subSpaceIds != null) {
          for (String subSpaceId : subSpaceIds) {
            buildSpaceComponentAvailableForUser(queryDescription, subSpaceId, ALL_COMPONENTS);
          }
        }
      } else {
        queryDescription.addComponent(componentId);
      }
    }
  }

  private Administration getAdministration() {
    return Administration.get();
  }

  @Override
  protected String getResourceBasePath() {
    return PATH;
  }

  @Override
  public String getComponentId() {
    return null;
  }

  @Override
  public void validateUserAuthorization(final UserPrivilegeValidation validation) {
  }
}
