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

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.*;
import org.silverpeas.core.admin.user.model.SilverpeasRole;
import org.silverpeas.core.contribution.attachment.model.DocumentType;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import org.silverpeas.components.kmelia.KmeliaPublicationHelper;
import org.silverpeas.components.kmelia.model.KmeliaPublication;
import org.silverpeas.components.kmelia.model.KmeliaPublicationSort;
import org.silverpeas.components.kmelia.service.KmeliaService;
import org.silverpeas.components.quickinfo.model.News;
import org.silverpeas.components.quickinfo.model.QuickInfoService;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.security.authorization.AccessControlContext;
import org.silverpeas.core.security.authorization.AccessControlOperation;
import org.silverpeas.core.security.authorization.PublicationAccessControl;
import org.silverpeas.core.security.authorization.SimpleDocumentAccessControl;
import org.silverpeas.core.admin.ProfiledObjectId;
import org.silverpeas.core.admin.component.model.ComponentInstLight;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.comment.service.CommentServiceProvider;
import org.silverpeas.core.contribution.attachment.AttachmentServiceProvider;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.contribution.attachment.util.SimpleDocumentList;
import org.silverpeas.core.contribution.publication.model.*;
import org.silverpeas.core.contribution.publication.service.PublicationService;
import org.silverpeas.core.io.media.image.thumbnail.ThumbnailSettings;
import org.silverpeas.core.node.model.NodeDetail;
import org.silverpeas.core.node.model.NodePK;
import org.silverpeas.core.node.service.NodeService;
import org.silverpeas.core.sharing.services.SharingServiceProvider;
import org.silverpeas.core.sharing.model.Ticket;
import org.silverpeas.core.admin.user.model.UserDetail;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Date;
import org.silverpeas.core.silverstatistics.access.service.StatisticService;
import org.silverpeas.core.util.ServiceProvider;
import org.silverpeas.core.util.file.FileServerUtils;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.kernel.bundle.LocalizationBundle;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.util.StringUtil;
import org.silverpeas.mobile.shared.dto.BaseDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.documents.AttachmentDTO;
import org.silverpeas.mobile.shared.dto.documents.PublicationDTO;
import org.silverpeas.mobile.shared.dto.documents.TopicDTO;
import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service de gestion des GED.
 */
@WebService
@Authorized
@Path(ServiceDocuments.PATH + "/{appId}")
public class ServiceDocuments extends AbstractRestWebService {

  static final String PATH = "mobile/documents";
  private OrganizationController organizationController = OrganizationController.get();

  @Context
  HttpServletRequest request;

  @PathParam("appId")
  private String componentId;

  /**
   * Retourne tous les topics de premier niveau d'un topic.
   */
  @GET
  @Produces(MediaType.APPLICATION_JSON)
  @Path("topics/{rootTopicId}")
  public List<TopicDTO> getTopics(@PathParam("appId") String instanceId,
      @PathParam("rootTopicId") String rootTopicId) throws Exception {
    return listTopics(new FolderAccess(instanceId), rootTopicId);
  }

  private List<TopicDTO> listTopics(FolderAccess access, String rootTopicId) throws Exception {
    String instanceId = access.instanceId;
    NodePK pk = new NodePK(rootTopicId == null || rootTopicId.isEmpty() ? "0" : rootTopicId, instanceId);
    NodeDetail root = getNodeBm().getDetail(pk);
    TopicDTO header = new TopicDTO();
    header.setRoot(true);
    boolean manager = canManageFolder(root);
    header.setFolderCreationAllowed(manager);
    // FolderResource.createNode cannot convey a custom rights dependency.
    header.setFolderCreationViaRest(manager && !access.rightsOnTopics && !root.haveRights());
    header.setFolderEditionAllowed(manager && !root.isRoot());
    if (header.isFolderEditionAllowed()) header.setDescription(root.getDescription());
    if (root.hasFather()) {
      header.setName(root.getName());
      header.setId(root.getId());
      header.setRemovable(canRemoveFolder(root));
    } else {
      header.setName(Administration.get().getComponentInstLight(instanceId).getLabel());
    }
    List<TopicDTO> topics = new ArrayList<>();
    topics.add(header);
    // getDetail already loads the ordered, translated direct children.
    Collection<NodeDetail> children = root.getChildrenDetails();
    if (children == null || children.isEmpty()) return topics;

    boolean count = getSettings().getBoolean("ged.folder.publicationCount.enabled", false);
    boolean coWriting = count && isCoWritingEnabled(instanceId);
    Map<String, NodeDetail> branches = new HashMap<>();
    if (count) {
      // Core builds the entire subtree in one pass. Keep the direct branches for counting.
      for (NodeDetail node : getNodeBm().getSubTree(pk)) {
        if (!node.getId().equals(pk.getId()) && pk.getId().equals(node.getFatherPK().getId())) {
          branches.put(node.getId(), node);
        }
      }
    }
    TopicDTO trash = null;
    for (NodeDetail child : children) {
      if (child.isUnclassified() || !access.allows(child) ||
          (child.isBin() && isSingleReader(access.profiles()))) continue;
      TopicDTO topic = new TopicDTO();
      topic.setId(child.getId());
      topic.setName(child.getName());
      // As in the previous one-level response, children are not embedded in this DTO.
      topic.setTerminal(true);
      topic.setPubCount(count
          ? countPublications(branches.getOrDefault(child.getId(), child), access, coWriting)
          : TopicDTO.COUNT_DISABLED);
      if (child.isBin()) {
        trash = topic;
      } else {
        topics.add(topic);
      }
    }
    if (trash != null) {
      topics.add(getSettings().getBoolean("ged.trash.display.atfirst", true) ? 0 : topics.size(), trash);
    }
    return topics;
  }

  private int countPublications(NodeDetail branch, FolderAccess access, boolean coWriting) {
    List<String> ids = new ArrayList<>();
    ids.add(branch.getId());
    ArrayDeque<NodeDetail> pending = new ArrayDeque<>();
    if (branch.getChildrenDetails() != null) pending.addAll(branch.getChildrenDetails());
    while (!pending.isEmpty()) {
      NodeDetail node = pending.removeFirst();
      if (access.allows(node)) ids.add(node.getId());
      // A child can have its own permissions even if its parent is restricted.
      if (node.getChildrenDetails() != null) pending.addAll(node.getChildrenDetails());
    }
    int total = 0;
    for (PublicationDetail publication : getPubBm().getDetailsByFatherIds(ids, access.instanceId, false)) {
      if (!publication.isDraft() || (coWriting
          ? access.canCoWrite(publication)
          : access.userId.equals(publication.getUpdaterId()))) {
        total++;
      }
    }
    return total;
  }

  /** Shared only by the two lists built for the current request. */
  private final class FolderAccess {
    private final String instanceId;
    private final String userId = getUser().getId();
    private final boolean rightsOnTopics;
    private final Map<String, String[]> profilesByDependency = new HashMap<>();
    private String[] profiles;

    FolderAccess(String instanceId) throws Exception {
      this.instanceId = instanceId;
      rightsOnTopics = isRightsOnTopicsEnabled(instanceId);
    }

    boolean allows(NodeDetail node) {
      return !rightsOnTopics || !node.haveRights() || node.canBeAccessedBy(getUser());
    }

    String[] profiles() {
      if (profiles == null) profiles = organizationController.getUserProfiles(userId, instanceId);
      return profiles;
    }

    String[] profilesFor(NodePK pk) {
      if (!rightsOnTopics) return profiles();
      String dependency = getNodeBm().getHeader(pk, false).getRightsDependsOn();
      return profilesByDependency.computeIfAbsent(dependency, id ->
          organizationController.getUserProfiles(userId, instanceId, ProfiledObjectId.fromNode(id)));
    }

    boolean canCoWrite(PublicationDetail publication) {
      if (!rightsOnTopics) return !isSingleReader(profiles());
      NodePK location = KmeliaService.get().getBestLocationOfPublicationForUser(publication.getPK(), userId);
      return !isSingleReader(profilesFor(location));
    }
  }

  private boolean isSingleReader(final String[] profiles) {
    for (String profile : profiles) {
      if (profile.equals("admin")) {
        return false;
      }
      if (profile.equals("publisher")) {
        return false;
      }
      if (profile.equals("writer")) {
        return false;
      }
    }
    return true;
  }

  private boolean isManager(final String[] profiles) {
    for (String profile : profiles) {
      if (profile.equals("admin")) {
        return true;
      }
    }
    return false;
  }

  private boolean isManagerOrPublisherOrWriter(final String[] profiles) {
    for (String profile : profiles) {
      if (profile.equals("admin")) {
        return true;
      }
      if (profile.equals("publisher")) {
        return true;
      }
      if (profile.equals("writer")) {
        return true;
      }
    }
    return false;
  }

  public String getUserTopicProfile(String nodeId, String componentId) {
    return KmeliaService.get()
        .getUserTopicProfile(new NodePK(nodeId, componentId), getUser().getId());
  }

  public boolean isTreeStructure(String componentId) {
    return KmeliaPublicationHelper.isTreeEnabled(componentId);
  }

  public int getDefaultSortValue(String instanceId) throws Exception {
    String defaultSortValue =
        getMainSessionController().getComponentParameterValue(instanceId, "publicationSort");
    if (!StringUtil.isDefined(defaultSortValue)) {
      defaultSortValue = getSettings().getString("publications.sort.default", "2");
    }
    return Integer.parseInt(defaultSortValue);
  }

  private boolean isManualSortingUsed(List<KmeliaPublication> publications) {
    for (KmeliaPublication publication : publications) {
      if (publication.getDetail().getExplicitRank() > 0) {
        return true;
      }
    }
    return false;
  }

  /**
   * Retourne les publications d'un topic (au niveau 1).
   */
  @GET
  @Path("publications/{topicId}")
  @Produces(MediaType.APPLICATION_JSON)
  public List<PublicationDTO> getPublications(@PathParam("appId") String instanceId,
      @PathParam("topicId") String topicId) throws Exception {
    return listPublications(new FolderAccess(instanceId), topicId);
  }

  private List<PublicationDTO> listPublications(FolderAccess access, String topicId) throws Exception {
    String instanceId = access.instanceId;
    final String userLanguage = getUser().getUserPreferences().getLanguage();
    LocalizationBundle resource =
        ResourceLocator.getLocalizationBundle("org.silverpeas.mobile.multilang.mobileBundle",
            userLanguage);
    ArrayList<PublicationDTO> pubs = new ArrayList<>();

    try {
      if (topicId == null || topicId.isEmpty()) {
        topicId = "0";
      }
      NodePK nodePK = new NodePK(topicId, instanceId);
      PublicationPK pubPK = new PublicationPK("useless", instanceId);
      List<KmeliaPublication> publications = new ArrayList<>(KmeliaService.get().getAuthorizedPublicationsOfFolder(nodePK,
          getUserTopicProfile(nodePK.getId(), pubPK.getInstanceId()), getUser().getId(),
          isTreeStructure(pubPK.getInstanceId())));
      final int sort;
      if (isManualSortingUsed(publications)) {
        // display publications according to manual order defined by admin
        sort = 99;
      } else {
        // display publications according to default sort defined on application level or instance
        // level
        sort = getDefaultSortValue(pubPK.getInstanceId());
      }
      new KmeliaPublicationSort(sort).withContentLanguage(userLanguage).sort(publications);

      if (publications.isEmpty()) return pubs;
      String[] profiles = access.profilesFor(nodePK);
      boolean manager = isManager(profiles);
      boolean contributor = isManagerOrPublisherOrWriter(profiles);
      List<PublicationDetail> visible = publications.stream().map(KmeliaPublication::getDetail)
          .filter(p -> isListed(p, access.userId, manager, contributor)).toList();
      if (visible.isEmpty()) return pubs;

      // Same operation as PublicationDetail.canBeModifiedBy, with Core's batched access checks.
      Set<PublicationRef> editable = PublicationAccessControl.get().filterAuthorizedByUser(
          access.userId, visible, AccessControlContext.init().onOperationsOf(AccessControlOperation.MODIFICATION))
          .map(PublicationRef::new).collect(Collectors.toSet());
      for (PublicationDetail publication : visible) {
        PublicationDTO dto = new PublicationDTO();
        dto.setId(publication.getId());
        dto.setVignette(getVignetteUrl(publication));
        dto.setDraft(publication.isDraft());
        dto.setPublishable(editable.contains(new PublicationRef(publication)));
        String name = publication.getName();
        if (publication.isDraft()) {
          name += " (" + resource.getString("publication.draft") + ")";
        } else if (publication.isValidationRequired()) {
          name += " (" + resource.getString("publication.tovalidate") + ")";
        } else if (publication.isRefused()) {
          name += " (" + resource.getString("publication.unvalidate") + ")";
        }
        dto.setName(name);
        pubs.add(dto);
      }
    } catch (Exception e) {
      SilverLogger.getLogger(this)
          .error("ServiceDocumentsImpl.getPublications", e);
      throw e;
    }

    return pubs;
  }

  // PublicationPK.equals compares the publication ID alone, including for aliases.
  private record PublicationRef(String instanceId, String id) {
    PublicationRef(PublicationDetail publication) {
      this(publication.getInstanceId(), publication.getId());
    }
  }

  static boolean isListed(PublicationDetail pub, String userId, boolean manager, boolean contributor) {
    if (pub.isDraft() && !userId.equals(pub.getUpdaterId())) return false;
    if (pub.isValidationRequired() || pub.isRefused()) return contributor;
    return manager || pub.isVisible();
  }

  private boolean isRightsOnTopicsEnabled(String instanceId) throws Exception {
    String value =
        getMainSessionController().getComponentParameterValue(instanceId, "rightsOnTopics");
    return StringUtil.getBooleanValue(value);
  }

  private boolean isCoWritingEnabled(String instanceId) throws Exception {
    String value = getMainSessionController().getComponentParameterValue(instanceId, "coWriting");
    return StringUtil.getBooleanValue(value);
  }

  private PublicationService getPubBm() {
    return PublicationService.get();
  }

  private NodeService getNodeBm() {
    return NodeService.get();
  }

  private StatisticService getStatisticService() {
    return ServiceProvider.getService(StatisticService.class);
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  @Path("publication/{id}")
  public PublicationDTO getPublication(@PathParam("id") String id,
      @QueryParam("contributionId") String contributionId, @QueryParam("type") String type,
      @QueryParam("refresh") boolean refresh) {
    SilverLogger.getLogger(this)
        .debug("ServiceDocumentsImpl.getPublication", "getPublication for id " + id);

    try {
      final String userLanguage = getUser().getUserPreferences().getLanguage();
      LocalizationBundle resource =
              ResourceLocator.getLocalizationBundle("org.silverpeas.mobile.multilang.mobileBundle",
                      userLanguage);
      SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");

      PublicationDetail pub = getPubBm().getDetail(new PublicationPK(id));

      PublicationDTO dto = new PublicationDTO();
      dto.setId(pub.getId());
      dto.setName(pub.getName());
      User creator = pub.getCreator();
      dto.setCreator(creator != null ? creator.getDisplayedName() : "");
      dto.setCreatorAvatar(creator != null ? creator.getSmallAvatar() : null);
      dto.setPublishable(isPublishable(pub));
      User updater = StringUtil.isDefined(pub.getUpdaterId())
          ? organizationController.getUserDetail(pub.getUpdaterId()) : null;
      dto.setUpdater(updater != null ? updater.getDisplayedName() : "");
      dto.setUpdaterAvatar(updater != null ? updater.getSmallAvatar() : null);
      dto.setVersion(pub.getVersion());
      dto.setDraft(pub.isDraft());
      if (pub.isDraft())  dto.setName(pub.getName() + " (" + resource.getString("publication.draft") + ")");

      dto.setDescription(pub.getDescription());
      if (pub.getThumbnail() != null) {
        dto.setVignette(pub.getThumbnail().getURL());
      }
      dto.setUpdateDate(sdf.format(pub.getLastUpdateDate()));
      dto.setCreationDate(sdf.format(pub.getCreationDate()));
      dto.setNotAllowedDownloads(new ArrayList<>());

      if (type.equals(ContentsTypes.Publication.toString())) {
        try {
          KmeliaPublication kPub = KmeliaService.get().getPublication(new PublicationPK(id), null);
          dto.setViewsNumber(kPub.getNbAccess());
        } catch (Exception e) {
          SilverLogger.getLogger(this).warn("Unable to get views number", e);
        }

        ResourceReference foreignKey = new ResourceReference(id, componentId);
        SimpleDocumentList<SimpleDocument> attachments = AttachmentServiceProvider.getAttachmentService().listAllDocumentsByForeignKey(foreignKey, null);
        ArrayList<String> notAllowedDownloads = new ArrayList<>();
        NodePK main = activeLocation(pub);
        boolean editable = main != null && pub.canBeModifiedBy(getUser());
        boolean editMetadata = editable && supportsDirectEdit(pub, main);
        if (editMetadata) {
          dto.setEditableName(pub.getName());
          dto.setDescriptionMode(descriptionMode());
        }
        dto.setRemovable(main != null && canRemovePublication(pub, main));
        var documentAccess = SimpleDocumentAccessControl.get();
        for (SimpleDocument attachment : attachments) {
          if (editMetadata && canEditFile(pub, attachment)) {
            dto.getEditableFiles().add(attachment.getId());
          }
          if (editable && canRemoveFile(pub, attachment)) {
            dto.getRemovableFiles().add(attachment.getId());
          }
          if (!documentAccess.isUserAuthorized(getUser().getId(), attachment,
              AccessControlContext.init().onOperationsOf(AccessControlOperation.DOWNLOAD))) {
            notAllowedDownloads.add(attachment.getId());
          }
        }
        dto.setNotAllowedDownloads(notAllowedDownloads);

      } else if (type.equals(ContentsTypes.News.toString())) {
        dto.setViewsNumber(QuickInfoService.get().getNews(new ResourceReference(contributionId, componentId)).getNbAccess());
      } else {
        dto.setViewsNumber(0);
      }

      if (type.equals("News")) {
        final ResourceReference ref = new ResourceReference(new PublicationPK(contributionId));
        dto.setCommentsNumber(
            CommentServiceProvider.getCommentService().getCommentsCountOnResource(type, ref));
      } else {
        final ResourceReference ref = new ResourceReference(new PublicationPK(id));
        dto.setCommentsNumber(
            CommentServiceProvider.getCommentService().getCommentsCountOnResource(type, ref));
      }
      dto.setInstanceId(pub.getInstanceId());
      String wysiwyg = pub.getContent().getRenderer().renderView();
      if (wysiwyg == null || !wysiwyg.trim().isEmpty() || !pub.getInfoId().equals("0")) {
        dto.setContent(true);
      }

      CompletePublication completePublication =
          PublicationService.get().getCompletePublication(pub.getPK());
      List<PublicationLink> linkedPublications = completePublication.getLinkList();
      List<PublicationDTO> linkedPub = new ArrayList<>();
      for (PublicationLink link : linkedPublications) {
        PublicationDetail pubLinked =
            getPubBm().getDetail(new PublicationPK(link.getTarget().getId()));
        PublicationDTO linkDto = new PublicationDTO();
        linkDto.setId(link.getTarget().getId());
        linkDto.setName(pubLinked.getName());
        linkDto.setUpdateDate(sdf.format(pubLinked.getLastUpdateDate()));
        linkedPub.add(linkDto);
      }
      dto.setLinkedPublications(linkedPub);

      if (!refresh) {
        ResourceReference resourceReference = new ResourceReference(id, pub.getInstanceId());
        getStatisticService().addStat(getUser().getId(), resourceReference, 1, "Publication");
      }

      return dto;
    } catch (Throwable e) {
      SilverLogger.getLogger(this)
          .error("ServiceDocumentsImpl.getPublication", e);
      throw e;
    }
  }

  private String getVignetteUrl(PublicationDetail pub) {
    if (!StringUtil.isDefined(pub.getImage())) {
      return null;
    }

    SettingBundle publicationSettings =
        ResourceLocator.getSettingBundle("org.silverpeas.publication.publicationSettings");
    SettingBundle kmeliaSettings =
        ResourceLocator.getSettingBundle("org.silverpeas.kmelia.settings.kmeliaSettings");

    int width = kmeliaSettings.getInteger("vignetteWidth", -1);
    int height = kmeliaSettings.getInteger("vignetteHeight", -1);
    ThumbnailSettings thumbnailSettings =
        ThumbnailSettings.getInstance(pub.getInstanceId(), width, height);

    String vignetteUrl;
    String w = String.valueOf(thumbnailSettings.getWidth());
    String h = String.valueOf(thumbnailSettings.getHeight());

    if (pub.getImage().startsWith("/")) {
      vignetteUrl = pub.getImage();
    } else {
      vignetteUrl =
          FileServerUtils.getUrl(pub.getPK().getComponentName(), "vignette", pub.getImage(),
              pub.getImageMimeType(), publicationSettings.getString("imagesSubDirectory"));
      if (StringUtil.isDefined(pub.getThumbnail().getCropFileName())) {
        // thumbnail is cropped, no resize
        w = null;
        h = null;
      } else {
        vignetteUrl += "&Size=" + StringUtil.defaultStringIfNotDefined(w) + "x" +
            StringUtil.defaultStringIfNotDefined(h);
      }
    }

    return vignetteUrl;
  }

  @POST
  @Produces(MediaType.APPLICATION_JSON)
  @Consumes(MediaType.APPLICATION_JSON)
  @Path("tickets")
  public List<TicketDTO> getTickets(@PathParam("appId") String appId, List<TicketDTO> tickets) throws Exception {
    for (TicketDTO dto : tickets) {
      Ticket ticket = ownedTicket(dto);
      dto.setCodeProtected(hasCode(ticket));
      dto.setComponentId(ticket.getComponentId());
      dto.setSharedObjectType(ticket.getSharedObjectType());
      dto.setSharedObjectId(String.valueOf(ticket.getSharedObjectId()));
      if (dto.getEndDate() != null) {
        dto.setEndDateStr(new SimpleDateFormat("yyyy-MM-dd").format(new Date(Long.parseLong(dto.getEndDate()))));
      }
      if (dto.getSharedObjectType().equalsIgnoreCase("Node")) {
        NodeDetail node = NodeService.get().getDetail(new NodePK(dto.getSharedObjectId(), dto.getComponentId()));
        dto.setName(node.getName());
      } else if (dto.getSharedObjectType().equalsIgnoreCase("Publication")) {
        PublicationDetail pub = PublicationService.get().getDetail(new PublicationPK(dto.getSharedObjectId()));
        dto.setName(pub.getName());
      } else {
        SimpleDocumentPK pk = new SimpleDocumentPK(dto.getSharedObjectId(), dto.getComponentId());
        pk.setOldSilverpeasId(Long.parseLong(dto.getSharedObjectId()));
        SimpleDocument doc = AttachmentServiceProvider.getAttachmentService()
            .searchDocumentById(pk, getUser().getUserPreferences().getLanguage());
        if (doc != null) {
          dto.setName(doc.getFilename());
        } else {
          dto.setName(dto.getSharedObjectId());
          dto.setValid("false");
        }
      }
    }
    return tickets;
  }

  private static boolean hasCode(Ticket ticket) {
    return ticket.getSecurityCode() != null && !ticket.getSecurityCode().isBlank();
  }

  private Ticket ownedTicket(TicketDTO request) {
    if (request == null || request.getToken() == null || request.getToken().isBlank()) {
      throw new BadRequestException();
    }
    Ticket ticket = SharingServiceProvider.getSharingTicketService().getTicket(request.getToken());
    if (ticket == null || !getUser().getId().equals(ticket.getCreatorId())) {
      throw new NotFoundException();
    }
    return ticket;
  }

  @POST
  @Produces(MediaType.APPLICATION_JSON)
  @Consumes(MediaType.APPLICATION_JSON)
  @Path("updateticket")
  public TicketDTO updateTicket(TicketDTO request) {
    Ticket ticket = ownedTicket(request);
    String newCode = request.getSecurityCode();
    if (newCode != null && (request.isRemoveCode() || !TicketDTO.validCode(newCode))) {
      throw new BadRequestException();
    }
    if ("0".equals(request.getValidity())) {
      ticket.setAsUnlimited();
    } else if ("1".equals(request.getValidity())) {
      ZoneId zone = ZoneId.systemDefault();
      try {
        LocalDate day = LocalDate.parse(request.getEndDateStr() == null ? "" : request.getEndDateStr());
        if (day.isBefore(LocalDate.now(zone)) || day.getYear() > 9999) {
          throw new BadRequestException();
        }
        int limit = ticket.getNbAccessMax();
        if (TicketDTO.supportsDownloadLimit(ticket.getSharedObjectType())) {
          String value = request.getNbAccessMax();
          limit = value == null || value.isBlank() ? 0 : Integer.parseInt(value);
          if (limit < 0 || (limit > 0 && limit <= ticket.getNbAccess())) {
            throw new BadRequestException();
          }
        }
        ticket.setEndDate(Date.from(day.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1)));
        ticket.setNbAccessMax(limit);
      } catch (DateTimeParseException | NumberFormatException e) {
        throw new BadRequestException();
      }
    } else {
      throw new BadRequestException();
    }
    if (request.isRemoveCode() || newCode != null) {
      ticket.setSecurityCode(newCode);
    }
    ticket.setLastModifier(UserDetail.from(getUser()));
    ticket.setUpdateDate(new Date());
    SharingServiceProvider.getSharingTicketService().updateTicket(ticket);
    TicketDTO result = new TicketDTO();
    result.setCodeProtected(hasCode(ticket));
    result.setToken(ticket.getToken());
    result.setNbAccess(String.valueOf(ticket.getNbAccess()));
    result.setNbAccessMax(String.valueOf(ticket.getNbAccessMax()));
    result.setValid(String.valueOf(ticket.isValid()));
    if (ticket.getEndDate() != null) {
      result.setEndDate(String.valueOf(ticket.getEndDate().getTime()));
      result.setEndDateStr(new SimpleDateFormat("yyyy-MM-dd").format(ticket.getEndDate()));
    }
    return result;
  }

  @POST
  @Produces(MediaType.APPLICATION_JSON)
  @Consumes(MediaType.APPLICATION_JSON)
  @Path("deletetickets")
  public List<TicketDTO> deleteTickets(@PathParam("appId") String appId, List<TicketDTO> tickets) throws Exception {
    if (tickets == null || tickets.isEmpty()) {
      throw new BadRequestException();
    }
    java.util.Set<String> keys = new java.util.LinkedHashSet<>();
    for (TicketDTO request : tickets) {
      keys.add(ownedTicket(request).getToken());
    }
    for (String token : keys) {
      SharingServiceProvider.getSharingTicketService().deleteTicket(token);
    }
    return tickets;
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  @Consumes(MediaType.APPLICATION_JSON)
  @Path("attachment/{attachmentId}")
  public AttachmentDTO getAttachment(@PathParam("attachmentId") String attachmentId,
      @PathParam("appId") String appId) throws Exception {
    SimpleDocumentPK pk = new SimpleDocumentPK(attachmentId, appId);
    SimpleDocument doc = AttachmentServiceProvider.getAttachmentService()
        .searchDocumentById(pk, getUser().getUserPreferences().getLanguage());
    return populate(doc, getUser());
  }

  private AttachmentDTO populate(SimpleDocument attachment, User user) {
    AttachmentDTO attach = new AttachmentDTO();
    attach.setTitle(attachment.getTitle());
    if (attachment.getTitle() == null || attachment.getTitle().isEmpty()) {
      attach.setTitle(attachment.getFilename());
    }
    attach.setDescription(attachment.getDescription());

    attach.setInstanceId(attachment.getInstanceId());
    attach.setId(attachment.getId());
    attach.setLang(attachment.getLanguage());
    attach.setUserId(user.getId());
    attach.setType(attachment.getContentType());
    attach.setAuthor(attachment.getCreatedBy());
    attach.setOrderNum(attachment.getOrder());
    attach.setSize(attachment.getSize());
    attach.setDownloadAllowed(attachment.isDownloadAllowedForRolesFrom(user));
    return attach;
  }

  @GET
  @Path("topicsAndPublications/{rootTopicId}")
  @Produces(MediaType.APPLICATION_JSON)
  public List<BaseDTO> getTopicsAndPublications(@PathParam("appId") String instanceId,
      @PathParam("rootTopicId") String rootTopicId) throws Exception {
    ArrayList<BaseDTO> list = new ArrayList<>();
    FolderAccess access = new FolderAccess(instanceId);
    list.addAll(listTopics(access, rootTopicId));
    list.addAll(listPublications(access, rootTopicId));
    return list;
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  @Path("nextpublication/{id}/{direction}")
  public PublicationDTO getNextPublication(@PathParam("appId") String instanceId, @PathParam("id") String id, @PathParam("direction") String direction) throws Exception {

    PublicationDTO dto = new PublicationDTO();
    try {
      PublicationPK pubPK = new PublicationPK(id);
      PublicationDetail pub = getPubBm().getDetail(pubPK);

      List<Location> locations = getPubBm().getAllLocations(pubPK);
      String folderId = locations.get(0).getLocalId();


      NodePK nodePK = new NodePK(folderId, instanceId);
      List<KmeliaPublication> publications = new ArrayList<>(KmeliaService.get().getAuthorizedPublicationsOfFolder(nodePK,
              getUserTopicProfile(nodePK.getId(), instanceId), getUser().getId(),
              isTreeStructure(instanceId)));


      int sort;
      if (isManualSortingUsed(publications)) {
        sort = 99;
      } else {
        sort = getDefaultSortValue(pubPK.getInstanceId());
      }
      new KmeliaPublicationSort(sort).withContentLanguage(getUser().getUserPreferences().getLanguage()).sort(publications);

      KmeliaPublication next = null;
      for (int i = 0; i < publications.size(); i++) {
        if (publications.get(i).getId().equals(id)) {
          if (direction.equalsIgnoreCase("right")) {
            if (i == publications.size() - 1) {
              next = publications.get(0);
            } else {
              next = publications.get(i + 1);
            }
          } else if (direction.equalsIgnoreCase("left")) {
            if (i == 0) {
              next = publications.get(publications.size() - 1);
            } else {
              next = publications.get(i - 1);
            }
          }
        }
      }
      
      dto.setId(next.getId());
      dto.setName(next.getName());
      dto.setDescription(next.getDescription());

    } catch(Throwable e) {
      SilverLogger.getLogger(this)
              .error("ServiceDocumentsImpl.getNextPublication", e);
      throw e;
    }

    return dto;
  }

  private boolean isPublishable(PublicationDetail pub) {
    return pub.canBeModifiedBy(getUser());
  }

  @POST
  @Path("publish/{pubId}")
  @Produces(MediaType.APPLICATION_JSON)
  public PublicationDTO publish(@PathParam("appId") String appId, @PathParam("pubId") String pubId) throws Exception {
    PublicationDTO dto = new PublicationDTO();
    if (appId.startsWith("quickinfo")) {
      News n = QuickInfoService.get().getNewsByForeignId(pubId);
      QuickInfoService.get().publish(new ResourceReference(n.getPK()), getUser().getId());
      dto.setName(QuickInfoService.get().getNews(new ResourceReference(n.getPK())).getName());
    } else {
      CompletePublication pub = PublicationService.get().getCompletePublication(new PublicationPK(pubId));
      NodePK nodePK = KmeliaService.get().getPublicationFatherPK(new PublicationPK(pubId, pub.getPublicationDetail().getInstanceId()));
      String profile = getUserTopicProfile(nodePK.getId(), appId);
      KmeliaService.get().draftOutPublication(new PublicationPK(pubId), new NodePK(nodePK.getId(), appId), profile);
      dto.setName(pub.getPublicationDetail().getName(getUser().getUserPreferences().getLanguage()));
    }
    return dto;
  }

  @Override
  protected String getResourceBasePath() {
    return PATH;
  }

  @Override
  public void validateUserAuthorization(UserPrivilegeValidation validation) {
    if (getComponentId() != null && !getComponentId().equalsIgnoreCase("null")) {
      super.validateUserAuthorization(validation);
    }
  }

  @Override
  public String getComponentId() {
    return this.componentId;
  }

  private boolean isGed(String instance) {
    return instance != null && instance.equals(componentId) && instance.matches("kmelia[0-9]+");
  }

  private boolean inTrash(NodePK pk) {
    return pk.isTrash() || (!pk.isRoot() && getNodeBm().getPath(pk).stream().anyMatch(NodeDetail::isBin));
  }

  // Node paths already contain the ancestor ids. Avoid a query per level on navigation.
  static boolean isRegularFolder(NodePK pk, String path) {
    return pk != null && pk.getId() != null && pk.getId().matches("[1-9][0-9]*")
        && !pk.isTrash() && !pk.isUnclassed() && path != null
        && !("/" + path + "/").contains("/" + NodePK.BIN_NODE_ID + "/");
  }

  private boolean canRemoveFolder(NodeDetail folder) {
    if (!isGed(folder.getNodePK().getInstanceId()) || !folder.hasFather()
        || !isRegularFolder(folder.getNodePK(), folder.getPath()) || folder.isRemoved()
        || !folder.canBeAccessedBy(getUser())) return false;
    return isManager(folder.getId()) || isManager(NodePK.ROOT_NODE_ID)
        || isManager(folder.getFatherPK().getId());
  }

  private boolean isManager(String id) {
    return SilverpeasRole.ADMIN.isInRole(getUserTopicProfile(id, componentId));
  }

  private NodePK activeLocation(PublicationDetail pub) {
    if (!isGed(pub.getInstanceId()) || pub.isRemoved() || !pub.canBeAccessedBy(getUser())) {
      return null;
    }
    NodePK main = getPubBm().getMainLocation(pub.getPK()).orElse(null);
    return main != null && isGed(main.getInstanceId()) && !main.isUnclassed()
        && !inTrash(main) ? main : null;
  }

  private boolean canRemovePublication(PublicationDetail pub, NodePK main) {
    return KmeliaPublicationHelper.isRemovable(componentId, getUser().getId(),
        getUserTopicProfile(main.getId(), componentId), pub.getCreator());
  }

  private boolean canRemoveFile(PublicationDetail pub, SimpleDocument file) {
    return file.getDocumentType() == DocumentType.attachment && isGed(file.getInstanceId())
        && pub.getId().equals(file.getForeignId()) && !file.isEdited()
        && SimpleDocumentAccessControl.get().isUserAuthorized(getUser().getId(), file,
            AccessControlContext.init().onOperationsOf(AccessControlOperation.DELETION));
  }

  @DELETE
  @Path("folders/{id:[0-9]+}")
  @Produces(MediaType.APPLICATION_JSON)
  public boolean removeFolder(@PathParam("id") String id) {
    NodePK pk = new NodePK(id, componentId);
    NodeDetail folder = getNodeBm().getHeader(pk, false);
    if (!canRemoveFolder(folder) || inTrash(pk)) throw new ForbiddenException();
    KmeliaService.get().deleteTopic(pk, getUser().getId());
    return inTrash(pk);
  }

  @DELETE
  @Path("publication/{id:[0-9]+}")
  @Produces(MediaType.APPLICATION_JSON)
  public boolean removePublication(@PathParam("id") String id) {
    PublicationDetail pub = getPubBm().getDetail(new PublicationPK(id));
    NodePK main = activeLocation(pub);
    if (main == null || !canRemovePublication(pub, main)) throw new ForbiddenException();
    // Never pass a client-supplied folder or the bin to the bulk deletion API.
    return KmeliaService.get().deletePublications(List.of(id), main, getUser().getId()).contains(id);
  }

  @DELETE
  @Path("publication/{id:[0-9]+}/files/{fileId}")
  @Produces(MediaType.APPLICATION_JSON)
  public boolean removeFile(@PathParam("id") String id, @PathParam("fileId") String fileId) {
    PublicationDetail pub = getPubBm().getDetail(new PublicationPK(id));
    if (activeLocation(pub) == null || !pub.canBeModifiedBy(getUser())) throw new ForbiddenException();
    var service = AttachmentServiceProvider.getAttachmentService();
    var files = service.listAllDocumentsByForeignKey(new ResourceReference(id, componentId), null);
    SimpleDocument file = files.stream().filter(f -> fileId.equals(f.getId()))
        .filter(f -> canRemoveFile(pub, f)).findFirst().orElseThrow(ForbiddenException::new);
    file.setUpdatedBy(getUser().getId());
    service.deleteAttachment(file);
    return true;
  }

  // The desktop workflow needs a separate working copy in these cases.
  private boolean supportsDirectEdit(PublicationDetail pub, NodePK main) {
    return !pub.isClone() && !pub.haveGotClone() && !(pub.isValid() &&
        StringUtil.getBooleanValue(getMainSessionController()
            .getComponentParameterValue(componentId, "publicationAlwaysVisible")) &&
        "writer".equals(getUserTopicProfile(main.getId(), componentId)));
  }

  private String descriptionMode() {
    String mode = getMainSessionController().getComponentParameterValue(componentId, "useDescription");
    return "0".equals(mode) || "2".equals(mode) ? mode : "1";
  }

  private boolean canEditFile(PublicationDetail pub, SimpleDocument file) {
    return file.getDocumentType() == DocumentType.attachment && isGed(file.getInstanceId())
        && pub.getId().equals(file.getForeignId()) && !file.isEdited()
        && file.canBeModifiedBy(getUser());
  }

  private PublicationDetail editablePublication(String id) {
    PublicationDetail pub = getPubBm().getDetail(new PublicationPK(id));
    NodePK main = activeLocation(pub);
    if (main == null || !pub.canBeModifiedBy(getUser()) || !supportsDirectEdit(pub, main)) {
      throw new ForbiddenException();
    }
    return pub;
  }

  static boolean validMetadata(String name, String description, boolean file, String mode) {
    return name != null && (file || !name.isBlank()) && name.length() <= 400
        && !name.contains("\n") && !name.contains("\r") && description != null
        && description.length() <= 2000 && (!"2".equals(mode) || !description.isBlank());
  }

  private void checkMetadata(Map<String, String> fields, boolean file, String mode,
      String name, String description) {
    if (fields == null || !validMetadata(fields.get("name"), fields.get("description"), file, mode)) {
      throw new BadRequestException();
    }
    if (!java.util.Objects.toString(name, "").equals(fields.get("originalName")) ||
        !java.util.Objects.toString(description, "").replace("\r\n", "\n")
            .equals(fields.get("originalDescription"))) {
      throw new WebApplicationException(409);
    }
  }

  @POST
  @Path("publication/{id:[0-9]+}/metadata")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public boolean editPublication(@PathParam("id") String id, Map<String, String> fields) {
    // Kmelia REST rebuilds a partial PublicationDetail. Keep the stored metadata and
    // check the original values before updating only the two mobile fields.
    PublicationDetail pub = editablePublication(id);
    String mode = descriptionMode();
    checkMetadata(fields, false, mode, pub.getName(), pub.getDescription());
    pub.setName(fields.get("name").strip());
    if (!"0".equals(mode)) pub.setDescription(fields.get("description"));
    pub.setUpdaterId(getUser().getId());
    KmeliaService.get().updatePublication(pub);
    return true;
  }

  @POST
  @Path("publication/{id:[0-9]+}/files/{fileId}/metadata")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public boolean editFile(@PathParam("id") String id, @PathParam("fileId") String fileId,
      Map<String, String> fields) {
    PublicationDetail pub = editablePublication(id);
    var service = AttachmentServiceProvider.getAttachmentService();
    var files = service.listAllDocumentsByForeignKey(new ResourceReference(id, componentId),
        getUser().getUserPreferences().getLanguage());
    SimpleDocument file = files.stream().filter(f -> fileId.equals(f.getId()))
        .filter(f -> canEditFile(pub, f)).findFirst().orElseThrow(ForbiddenException::new);
    checkMetadata(fields, true, "1", file.getTitle(), file.getDescription());
    file.setTitle(fields.get("name").strip());
    file.setDescription(fields.get("description"));
    file.setUpdatedBy(getUser().getId());
    file.setLastUpdateDate(new Date());
    service.updateAttachment(file, true, true);
    return true;
  }

  private boolean canManageFolder(NodeDetail folder) {
    return folder != null && isGed(folder.getNodePK().getInstanceId())
        && isTreeStructure(componentId) && !folder.isRemoved()
        && !NodeDetail.FILE_LINK_TYPE.equals(folder.getNodeType())
        && (folder.isRoot() || (folder.hasFather() &&
            isRegularFolder(folder.getNodePK(), folder.getPath())))
        && folder.canBeAccessedBy(getUser()) && isManager(folder.getId());
  }

  static boolean validFolderMetadata(String name, String description) {
    return validMetadata(name, description, false, "1") && name.length() <= TopicDTO.NAME_LIMIT
        && description.length() <= TopicDTO.DESCRIPTION_LIMIT;
  }

  private NodeDetail managedFolder(String id, Map<String, String> fields, boolean creating) {
    NodePK pk = new NodePK(id, componentId);
    if (!isGed(componentId) || (!creating && pk.isRoot()) || pk.isTrash() || pk.isUnclassed()) {
      throw new ForbiddenException();
    }
    NodeDetail folder = getNodeBm().getHeader(pk, true);
    if (!canManageFolder(folder) || !id.equals(folder.getId()) || inTrash(pk)) {
      throw new ForbiddenException();
    }
    if (fields == null || !validFolderMetadata(fields.get("name"), fields.get("description"))) {
      throw new BadRequestException();
    }
    return folder;
  }

  @POST
  @Path("folders/{id:[0-9]+}/children")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public boolean createFolder(@PathParam("id") String id, Map<String, String> fields) {
    NodeDetail parent = managedFolder(id, fields, true);
    // Apply the same sibling-name check as FolderResource for inherited permissions.
    String name = fields.get("name").strip();
    var siblings = KmeliaService.get().getFolderChildren(parent.getNodePK(), getUser().getId());
    if (siblings != null && siblings.stream().anyMatch(node -> name.equals(node.getName()))) {
      throw new WebApplicationException(406);
    }
    NodeDetail child = new NodeDetail(NodePK.UNDEFINED_NODE_ID, name,
        fields.get("description"), 0, id);
    child.getNodePK().setComponentName(componentId);
    child.getNodePK().setSpace(organizationController.getComponentInstLight(componentId).getDomainFatherId());
    child.setCreatorId(getUser().getId());
    // Match Kmelia's "father" option, including rights inherited from an ancestor.
    child.setRightsDependsOn(parent.getRightsDependsOn());
    KmeliaService.get().addSubTopic(parent.getNodePK(), child, "None");
    return true;
  }

  @POST
  @Path("folders/{id:[0-9]+}/metadata")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public boolean editFolder(@PathParam("id") String id, Map<String, String> fields) {
    NodeDetail folder = managedFolder(id, fields, false);
    checkMetadata(fields, false, "1", folder.getName(), folder.getDescription());
    folder.setName(fields.get("name").strip());
    folder.setDescription(fields.get("description"));
    KmeliaService.get().updateTopic(folder, "None");
    return true;
  }
}
