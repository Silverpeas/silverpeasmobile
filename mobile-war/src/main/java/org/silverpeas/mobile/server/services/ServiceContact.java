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

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import org.apache.commons.lang3.ArrayUtils;
import org.silverpeas.core.admin.service.AdminException;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.GroupDetail;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.admin.user.model.UserFull;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.contact.model.CompleteContact;
import org.silverpeas.core.contact.service.ContactService;
import org.silverpeas.core.contribution.content.form.PagesContext;
import org.silverpeas.mobile.server.services.helpers.DirectoryOrder;
import org.silverpeas.mobile.server.services.helpers.DirectoryFields;
import org.silverpeas.core.index.search.SearchEngineProvider;
import org.silverpeas.core.index.search.model.MatchingIndexEntry;
import org.silverpeas.core.index.search.model.ParseException;
import org.silverpeas.core.index.search.model.QueryDescription;
import org.silverpeas.core.socialnetwork.relationship.RelationShipService;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.kernel.bundle.LocalizationBundle;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.util.StringUtil;
import org.silverpeas.mobile.server.common.SpMobileLogModule;
import org.silverpeas.mobile.server.helpers.DataURLHelper;
import org.silverpeas.mobile.server.services.helpers.UserHelper;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import org.silverpeas.mobile.shared.dto.contact.ContactFilters;
import org.silverpeas.mobile.shared.dto.contact.ContactScope;

import java.util.*;

@WebService
@Authorized
@Path(ServiceContact.PATH)
public class ServiceContact extends AbstractRestWebService {

    @Context
    HttpServletRequest request;

    static final String PATH = "mobile/contact";

    @Inject
    private OrganizationController organizationController;
    @Inject
    private RelationShipService relationShipService;

    private List<String> getUserProperties() {
        List<String> userProperties = new ArrayList<>();
        String properties = getSettings().getString("directory.user.properties", "");
        StringTokenizer stkU = new StringTokenizer(properties, ",");
        while (stkU.hasMoreTokens()) {
            userProperties.add(stkU.nextToken().trim());
        }
        return userProperties;
    }

    private List<String> getContactProperties() {
        List<String> contactProperties = new ArrayList<>();
        String formProperties = getSettings().getString("directory.contact.properties", "");
        StringTokenizer stkC = new StringTokenizer(formProperties, ",");
        while (stkC.hasMoreTokens()) {
            contactProperties.add(stkC.nextToken().trim());
        }
        return contactProperties;
    }

    private List<String> getDomainIds() {
        List<String> domainsIds = new ArrayList<>();
        String domains = getSettings().getString("directory.domains", "");

        StringTokenizer stk = new StringTokenizer(domains, ",");
        while (stk.hasMoreTokens()) {
            domainsIds.add(stk.nextToken());
        }
        return domainsIds;
    }


    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/contact/{userId}/")
    public DetailUserDTO getContact(@PathParam("userId") String userId,
            @QueryParam("instance") String instance) throws AdminException {
        if (StringUtil.isDefined(instance)) {
            if (getContactComponentIds().contains(instance)) {
                for (CompleteContact contact : visibleContacts(instance)) {
                    if (userId.equals(contact.getPK().getId())) return populate(contact, false);
                }
            }
            throw new NotFoundException();
        }
        UserDetail user = Administration.get().getUserDetail(userId);
        if (user == null) throw new NotFoundException();
        return populate(user, false);
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Path("paging/{type}/")
    public List<DetailUserDTO> getContacts(@PathParam("type") String type,
            @DefaultValue("") @QueryParam("filter") String filter,
            @QueryParam("pageSize") int pageSize, @QueryParam("startIndex") int startIndex)
            throws AdminException {
        String query = filter.strip();
        if (ContactFilters.ALL_EXT.equals(type)) {
            List<String> instances = getContactComponentIds();
            Set<String> matches = search(query, instances, "Contact");
            List<CompleteContact> contacts = new ArrayList<>();
            for (String instance : instances) {
                for (CompleteContact contact : visibleContacts(instance)) {
                    if (matches == null || matches.contains(instance + ":" + contact.getPK().getId())) {
                        contacts.add(contact);
                    }
                }
            }
            contacts.sort(DirectoryOrder.byName(CompleteContact::getLastName,
                    CompleteContact::getFirstName, c -> c.getPK().getInstanceId() + ":" + c.getPK().getId()));
            return page(contacts, startIndex, pageSize);
        }
        List<String> domains = getDomainIds();
        List<UserDetail> users;
        if (ContactFilters.ALL.equals(type) && query.isEmpty()) {
            users = new ArrayList<>(Administration.get().getUsersOfDomains(domains));
        } else {
            Set<String> ids = search(query, List.of(UserDetail.USER_COMPONENT), "UserFull");
            if (ContactFilters.MY.equals(type)) {
                Set<String> personal = new HashSet<>(relationShipService.getMyContactsIds(
                        Integer.parseInt(getUser().getId())));
                if (ids != null) personal.retainAll(ids);
                ids = personal;
            } else if (!ContactFilters.ALL.equals(type)) {
                throw new BadRequestException();
            }
            users = new ArrayList<>();
            if (ids != null && !ids.isEmpty()) {
                Collections.addAll(users, Administration.get().getUserDetails(ids.toArray(String[]::new)));
            }
        }
        users.removeIf(user -> user == null || !user.isActivatedState() ||
                (!domains.isEmpty() && !domains.contains(user.getDomainId())));
        users.sort(DirectoryOrder.byName(UserDetail::getLastName, UserDetail::getFirstName, UserDetail::getId));
        return page(users, startIndex, pageSize);
    }

    private List<DetailUserDTO> page(List<?> sorted, int offset, int size) {
        getHttpServletResponse().setHeader("X-Total-Count", Integer.toString(sorted.size()));
        return DirectoryOrder.slice(sorted, offset, size).stream().map(item -> populate(item, true))
                .filter(Objects::nonNull).toList();
    }

    private List<CompleteContact> visibleContacts(String instance) {
        Map<String, CompleteContact> contacts = new LinkedHashMap<>();
        for (CompleteContact contact : ContactService.get().getVisibleContacts(instance)) {
            if (!StringUtil.isDefined(contact.getUserId())) {
                contacts.putIfAbsent(contact.getPK().getId(), contact);
            }
        }
        return new ArrayList<>(contacts.values());
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Path("{type}/")
    public List<DetailUserDTO> getContactsFiltered(@PathParam("type") String type, @QueryParam("filter") String filter)
          throws AdminException {
        ArrayList<DetailUserDTO> listUsers = new ArrayList<>();
        try {
            if (type.equals(ContactScope.group.name())) {
                String[] groupsIds = filter.split(",");
                GroupDetail[] groups = Administration.get().getGroups(groupsIds);
                List<User> users = new ArrayList<>();
                for (GroupDetail group : groups) {
                    users.addAll(group.getAllUsers());
                }
                users = new ArrayList<>(new HashSet<>(users));
                for (User user : users) {
                    DetailUserDTO userDTO = populate(user, true);
                    listUsers.add(userDTO);
                }
            } else if (type.equals(ContactScope.domain.name())) {
                String[] domainsIds = filter.split(",");
                UserDetail[] users = null;
                for (String domainId : domainsIds) {
                    if (users == null) {
                        users = Administration.get().getUsersOfDomain(domainId);
                    } else {
                        users = ArrayUtils.addAll(users, Administration.get().getUsersOfDomain(domainId));
                    }
                }

                Objects.requireNonNull(users);
                for (User user : users) {
                    DetailUserDTO userDTO = populate(user, true);
                    listUsers.add(userDTO);
                }
            } else if (type.isEmpty()) {
                List<UserDetail> users = Administration.get().getAllUsers();
                for (User user : users) {
                    DetailUserDTO userDTO = populate(user, true);
                    listUsers.add(userDTO);
                }
            }
        } catch (Exception e) {
            SilverLogger.getLogger(this)
                    .error("ServiceContact.getContactsFiltered", "root.EX_NO_MESSAGE", e);
            throw e;
        }

        listUsers.removeIf(Objects::isNull);
        listUsers.sort(DirectoryOrder.byName(DetailUserDTO::getLastName, DetailUserDTO::getFirstName,
                DetailUserDTO::getId));
        return listUsers;
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Path("hasContacts/")
    public ContactFilters hasContacts() {
        ContactFilters result = new ContactFilters();
        result.setHasContacts(getContactComponentIds().stream().anyMatch(instance ->
                ContactService.get().getVisibleContacts(instance).stream()
                        .anyMatch(contact -> !StringUtil.isDefined(contact.getUserId()))));
        result.setHasPersonnalContacts(!relationShipService.getMyContactsIds(
                Integer.parseInt(getUser().getId())).isEmpty());
        return result;
    }

    // Prefix queries skip the language analysis applied to indexed names. Keep both
    // alternatives inside the same required clause, including for multi-word names.
    static String directoryQuery(String query) {
        StringJoiner terms = new StringJoiner(" AND ", "(", ")");
        for (String word : query.strip().split("\\s+")) {
            if (!word.matches("[\\p{L}\\p{M}\\p{N}_.@’'-]+")) {
                return query + "*";
            }
            terms.add("(" + word + " OR " + word + "*)");
        }
        return terms.toString();
    }

    // Keep the Core full-text search (including indexed profile fields). Resolve users in bulk.
    private Set<String> search(String query, List<String> components, String type) {
        if (query.isEmpty()) return null;
        Set<String> matches = new HashSet<>();
        if (components.isEmpty()) return matches;
        try {
            QueryDescription description = new QueryDescription(directoryQuery(query));
            for (String component : components) description.addComponent(component);
            for (MatchingIndexEntry entry : SearchEngineProvider.getSearchEngine().search(description).getEntries()) {
                if (type.equals(entry.getObjectType())) {
                    matches.add("Contact".equals(type) ? entry.getComponent() + ":" + entry.getObjectId()
                            : entry.getObjectId());
                }
            }
        } catch (ParseException e) {
            SilverLogger.getLogger(this).warn(e);
        }
        return matches;
    }

    private List<String> getContactComponentIds() {
        String[] appIds =
                organizationController.getComponentIdsForUser(getUser().getId(), "yellowpages");
        List<String> result = new ArrayList<>();
        for (String appId : appIds) {
            String param =
                    organizationController.getComponentParameterValue(appId, "displayedInDirectory");
            if (StringUtil.getBooleanValue(param)) {
                result.add(appId);
            }
        }
        return result;
    }

    private DetailUserDTO populate(Object user, boolean filtered) {
        if (user instanceof UserDetail) {
            UserDetail userDetail = (UserDetail) user;
            SilverLogger.getLogger(this).debug(SpMobileLogModule.getName(), "ServiceContact.populate",
                    "User id=" + userDetail.getId());
            UserFull userFull = UserFull.getById(userDetail.getId());
            DetailUserDTO dto = null;
            if (userFull != null) {
                dto = new DetailUserDTO();
                UserHelper.initUserDTO(userFull, dto);
                dto.setConnected(userFull.isConnected());
                dto.setDirectoryInitial(DirectoryOrder.initial(dto.getLastName(), dto.getFirstName()));
                String language = getUser().getUserPreferences().getLanguage();
                String path = userDetail.getDomain().getSettings().getString("property.ResourceFile");
                LocalizationBundle labels = ResourceLocator.getLocalizationBundle(path, language);
                DirectoryFields.populate(dto, userFull, getUser().getId(), language, labels,
                        filtered ? getUserProperties() : null);
                String avatar = getAvatar(userDetail, filtered ? getSettings().getString("avatar.size", "24x")
                        : getSettings().getString("profil.avatar.size", "96x"));
                dto.setAvatar(avatar);
            }
            return dto;
        } else if (user instanceof CompleteContact contact) {
            DetailUserDTO dto = new DetailUserDTO();
            dto.setId(contact.getPK().getId());
            dto.setContactInstance(contact.getPK().getInstanceId());
            dto.setFirstName(contact.getFirstName());
            dto.setLastName(contact.getLastName());
            dto.setDirectoryInitial(DirectoryOrder.initial(dto.getLastName(), dto.getFirstName()));
            dto.seteMail(contact.getEmail());
            dto.setPhoneNumber(contact.getPhone());
            dto.setFaxPhoneNumber(contact.getFax());
            dto.setAvatar("");
            List<String> selection = filtered ? getContactProperties() : null;
            if (!filtered || !selection.isEmpty()) {
                PagesContext context = new PagesContext();
                context.setComponentId(dto.getContactInstance());
                context.setObjectId(dto.getId());
                context.setUserId(getUser().getId());
                context.setLanguage(getUser().getUserPreferences().getLanguage());
                DirectoryFields.appendForm(dto, contact.getViewForm(), context, selection, new ArrayList<>());
            }
            return dto;
        }
        return null;
    }

    private static String getAvatar(UserDetail userDetail, String size) {
        String avatar;
        if (DataURLHelper.hasPersonnalizedAvatar(userDetail.getAvatarFileName())) {
            avatar = "/silverpeas/display/avatar/" + size + "/" + userDetail.getLogin() + ".jpg";
        } else {
            avatar = "/silverpeas/directory/jsp/icons/avatar.png";
        }
        return avatar;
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