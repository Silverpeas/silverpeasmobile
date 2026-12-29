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
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import org.silverpeas.components.resourcesmanager.ResourcesManagerProvider;
import org.silverpeas.components.resourcesmanager.model.Reservation;
import org.silverpeas.components.resourcesmanager.model.Resource;
import org.silverpeas.components.resourcesmanager.model.ResourceStatus;
import org.silverpeas.components.resourcesmanager.model.ResourceValidator;
import org.silverpeas.components.resourcesmanager.service.ReservationService;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.notification.NotificationException;
import org.silverpeas.core.notification.user.client.NotificationMetaData;
import org.silverpeas.core.notification.user.client.NotificationParameters;
import org.silverpeas.core.notification.user.client.NotificationSender;
import org.silverpeas.core.notification.user.client.UserRecipient;
import org.silverpeas.core.ui.DisplayI18NHelper;
import org.silverpeas.core.util.DateUtil;
import org.silverpeas.core.util.Link;
import org.silverpeas.core.util.ServiceProvider;
import org.silverpeas.core.util.URLUtil;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.kernel.bundle.LocalizationBundle;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.mobile.shared.dto.reservations.Errors;
import org.silverpeas.mobile.shared.dto.reservations.ReservationDTO;
import org.silverpeas.mobile.shared.dto.reservations.ResourceDTO;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;
import java.util.Comparator;
import org.silverpeas.components.resourcesmanager.service.ReservedResourceService;
import org.silverpeas.components.resourcesmanager.service.ResourcesManager;
import org.silverpeas.components.resourcesmanager.model.ReservedResource;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@WebService
@Authorized
@Path(ServiceResourcesManager.PATH + "/{appId}")
public class ServiceResourcesManager extends AbstractRestWebService {

  @Context
  HttpServletRequest request;

  @PathParam("appId")
  private String componentId;

  private NotificationSender notifSender;

  static final String PATH = "mobile/resourcesManager";

  private ResourcesManager manager() {
    return ResourcesManagerProvider.getResourcesManager();
  }

  // New clients exchange instants. Still accept local ISO values from older clients.
  static Date parseDate(String value) {
    try {
      if (value.matches("[0-9]+")) return new Date(Long.parseLong(value));
      LocalDateTime local = LocalDateTime.parse(value.replace(' ', 'T'));
      return Date.from(local.atZone(ZoneId.systemDefault()).toInstant());
    } catch (RuntimeException invalid) {
      throw new BadRequestException();
    }
  }

  static String dateError(Date start, Date end, Date now) {
    if (!end.after(start)) return Errors.dateOrder.toString();
    return start.before(now) ? Errors.earlierDate.toString() : "";
  }

  @GET
  @Produces(MediaType.TEXT_PLAIN)
  @Path("resources/checkdates/{startDate}/{endDate}")
  public String checkDates(@PathParam("startDate") String startDate,
      @PathParam("endDate") String endDate) {
    return dateError(parseDate(startDate), parseDate(endDate), new Date());
  }

  private Reservation owned(String id) {
    if (id == null || !id.matches("[1-9][0-9]*")) throw new BadRequestException();
    Reservation item = manager().getReservation(componentId, Long.valueOf(id));
    if (item == null || !componentId.equals(item.getInstanceId()) ||
        !getUser().getId().equals(item.getUserId())) throw new NotFoundException();
    return item;
  }

  private List<Resource> available(Date start, Date end, Reservation editing) {
    if (!dateError(start, end, new Date()).isEmpty()) throw new BadRequestException();
    List<Resource> resources = new ArrayList<>(manager().getBookableResources(componentId));
    if (resources.isEmpty()) return resources;
    List<Long> ids = resources.stream().map(Resource::getIdAsLong).toList();
    Set<Long> busy = new HashSet<>();
    for (Resource r : manager().getReservedResources(componentId, ids, start, end,
        editing == null ? null : editing.getIdAsLong())) busy.add(r.getIdAsLong());
    resources.removeIf(r -> busy.contains(r.getIdAsLong()));
    return resources;
  }

  private ResourceDTO resource(Resource r, String status) {
    ResourceDTO dto = new ResourceDTO();
    dto.setId(r.getId());
    dto.setName(r.getName());
    dto.setCategoryId(r.getCategory().getId());
    dto.setCategoryName(r.getCategory().getName());
    dto.setDescription(r.getDescription());
    dto.setReservationStatus(status);
    return dto;
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  @Path("resources/available/{startDate}/{endDate}")
  public List<ResourceDTO> getAvailableResources(@PathParam("startDate") String startDate,
      @PathParam("endDate") String endDate, @QueryParam("editing") String editing) {
    Reservation item = editing == null ? null : owned(editing);
    List<ResourceDTO> result = new ArrayList<>();
    long userId = Long.parseLong(getUser().getId());
    for (Resource r : available(parseDate(startDate), parseDate(endDate), item)) {
      boolean approval = !r.getManagers().isEmpty() &&
          r.getManagers().stream().noneMatch(m -> m.getManagerId() == userId);
      result.add(resource(r, approval ? ResourceStatus.STATUS_FOR_VALIDATION : null));
    }
    return result;
  }

  @DELETE
  @Produces(MediaType.APPLICATION_JSON)
  @Consumes(MediaType.APPLICATION_JSON)
  @Path("/reservation")
  public void deleteReservation(ReservationDTO reservation) {
    Reservation item = owned(reservation.getId());
    if (!item.getEndDate().after(new Date())) throw new BadRequestException();
    manager().deleteReservation(item.getIdAsLong(), componentId);
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  @Path("/reservations/my")
  public List<ReservationDTO> getMyReservations(@QueryParam("from") String from,
      @QueryParam("until") String until) {
    long start = from == null ? System.currentTimeMillis() : Long.parseLong(from);
    long end = until == null ? DateUtil.MAXIMUM_DATE.getTime() : Long.parseLong(until);
    if (end <= start) throw new BadRequestException();
    List<Reservation> list = ServiceProvider.getService(ReservationService.class)
        .findAllReservationsInRange(componentId, Integer.parseInt(getUser().getId()),
            String.valueOf(start), String.valueOf(end));
    return list.stream().sorted(Comparator.comparing(Reservation::getBeginDate))
        .map(this::populate).toList();
  }

  private List<ReservedResource> booked(Reservation item) {
    return ServiceProvider.getService(ReservedResourceService.class)
        .findAllReservedResourcesOfReservation(item.getIdAsLong());
  }

  @POST
  @Produces(MediaType.APPLICATION_JSON)
  @Consumes(MediaType.APPLICATION_JSON)
  @Path("saveReservation")
  public ReservationDTO saveReservation(ReservationDTO dto) {
    if (dto == null || dto.getEvenement() == null || dto.getEvenement().isBlank() ||
        dto.getEvenement().length() > ReservationDTO.TITLE_LIMIT ||
        (dto.getReason() != null && dto.getReason().length() > ReservationDTO.REASON_LIMIT) ||
        dto.getResources() == null || dto.getResources().isEmpty()) throw new BadRequestException();
    Date start = parseDate(dto.getStartDate());
    Date end = parseDate(dto.getEndDate());
    Reservation item = dto.getId() == null ? null : owned(dto.getId());
    if (item != null && !item.getBeginDate().after(new Date())) throw new BadRequestException();
    Set<String> free = new HashSet<>();
    for (Resource r : available(start, end, item)) free.add(r.getId());
    List<Long> ids = new ArrayList<>();
    for (ResourceDTO r : dto.getResources()) {
      if (r == null || !free.remove(r.getId())) throw new WebApplicationException(409);
      ids.add(Long.valueOf(r.getId()));
    }
    boolean create = item == null;
    boolean dateChanged = create || !start.equals(item.getBeginDate()) || !end.equals(item.getEndDate());
    Set<Long> previous = new HashSet<>();
    if (create) {
      item = new Reservation();
      item.setInstanceId(componentId);
      item.setUserId(getUser().getId());
      item.setPlace("");
    } else {
      for (ReservedResource link : booked(item)) previous.add(link.getResourceId());
    }
    item.setEvent(dto.getEvenement().trim());
    item.setBeginDate(start);
    item.setEndDate(end);
    item.setReason(dto.getReason());
    if (create) manager().saveReservation(item, ids);
    else manager().updateReservation(item, ids, dateChanged);
    ReservationDTO saved = populate(item);
    for (ResourceDTO r : saved.getResources()) {
      Long id = Long.valueOf(r.getId());
      if (ResourceStatus.STATUS_FOR_VALIDATION.equals(r.getReservationStatus()) &&
          (dateChanged || !previous.contains(id))) {
        try {
          sendNotificationForValidation(id, item.getIdAsLong());
        } catch (Exception e) {
          SilverLogger.getLogger(this).error(e);
          saved.setNotificationFailed(true);
        }
      }
    }
    return saved;
  }

  private ReservationDTO populate(Reservation item) {
    ReservationDTO dto = new ReservationDTO();
    dto.setId(item.getId());
    dto.setEvenement(item.getEvent());
    dto.setStartDate(String.valueOf(item.getBeginDate().getTime()));
    dto.setEndDate(String.valueOf(item.getEndDate().getTime()));
    dto.setReason(item.getReason());
    dto.setStatus(item.getStatus());
    List<ResourceDTO> resources = new ArrayList<>();
    for (ReservedResource link : booked(item)) {
      resources.add(resource(link.getResource(), link.getStatus()));
    }
    dto.setResources(resources);
    return dto;
  }

  private void sendNotificationForValidation(Long resourceId, Long reservationId)
      throws NotificationException {
    Resource resource = getResource(resourceId);
    String status = ResourcesManagerProvider.getResourcesManager()
        .getResourceOfReservationStatus(resourceId, reservationId);
    if (ResourceStatus.STATUS_FOR_VALIDATION.equals(status)) {
      // envoyer une notification aux responsables de la ressource
      String user = getUser().getDisplayedName();

      LocalizationBundle message = ResourceLocator.getLocalizationBundle(
          "org.silverpeas.resourcesmanager.multilang.resourcesManagerBundle",
          DisplayI18NHelper.getDefaultLanguage());

      StringBuilder messageBody = new StringBuilder();

      // liste des responsables (de la ressource) à notifier
      List<ResourceValidator> validators =
          ResourcesManagerProvider.getResourcesManager().getManagers(resource.getIdAsLong());
      List<UserRecipient> managers = new ArrayList<UserRecipient>(validators.size());
      if (!ResourcesManagerProvider.getResourcesManager()
          .isManager(Long.parseLong(getUser().getId()), resourceId)) {
        // envoie de la notification seulement si le user courant n'est pas aussi responsable
        for (ResourceValidator validator : validators) {
          managers.add(new UserRecipient(String.valueOf(validator.getManagerId())));
        }
        String url = URLUtil.getURL(null, getComponentId()) + "ViewReservation?reservationId=" +
            reservationId;

        String subject = message.getString("resourcesManager.notifSubject");
        messageBody = messageBody.append(user).append(" ")
            .append(message.getString("resourcesManager.notifBody")).append(" '")
            .append(resource.getName()).append("'");

        NotificationMetaData notifMetaData =
            new NotificationMetaData(NotificationParameters.PRIORITY_NORMAL, subject,
                messageBody.toString());

        for (String language : DisplayI18NHelper.getLanguages()) {
          message = ResourceLocator.getLocalizationBundle(
              "org.silverpeas.resourcesmanager.multilang.resourcesManagerBundle", language);
          subject = message.getString("resourcesManager.notifSubject");
          messageBody = new StringBuilder();
          messageBody = messageBody.append(user).append(" ")
              .append(message.getString("resourcesManager.notifBody")).append(" '")
              .append(resource.getName()).append("'.");
          notifMetaData.addLanguage(language, subject, messageBody.toString());

          Link link =
              new Link(url, message.getString("resourcesManager.notifReservationLinkLabel"));
          notifMetaData.setLink(link, language);
        }

        notifMetaData.addUserRecipients(managers);
        setMetaData(notifMetaData);
        // 2. envoie de la notification aux responsables
        getNotificationSender().notifyUser(notifMetaData);
      }
    }
  }

  public Resource getResource(Long id) {
    return ResourcesManagerProvider.getResourcesManager().getResource(id);
  }

  public NotificationSender getNotificationSender() {
    if (notifSender == null) {
      notifSender = new NotificationSender(getComponentId());
    }
    return notifSender;
  }

  private void setMetaData(NotificationMetaData notifMetaData) {
    notifMetaData.setComponentId(getComponentId());
    notifMetaData.setSender(getUser().getId());
  }

  @Override
  protected String getResourceBasePath() {
    return PATH;
  }

  @Override
  public String getComponentId() {
    return this.componentId;
  }

}
