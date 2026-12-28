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

package org.silverpeas.mobile.shared.services.rest;

import elemental2.core.Global;
import elemental2.core.JsArray;
import jsinterop.base.Js;
import jsinterop.base.JsPropertyMap;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.shared.dto.TaskDTO;

import java.util.List;

/**
 * @author svu
 */
public class ServiceTask extends AbstractService {

  public final static String PATH = "/silverpeas/services/mobile/personalTask";

  public void loadTasks(RestCallback<List<TaskDTO>> callback) {
    get(PATH + "/all/",
            this::mapTasks,
            callback);
  }

  private List<TaskDTO> mapTasks(Object result) {
    return mapArray(result, TaskDTO::fromJSON);
  }

  public void updateTask(TaskDTO task, RestCallback<Void> callback) {
    put(PATH,
            Global.JSON.stringify(Js.asAny(task.toJSON())),
            null,
            callback);
  }

  public void updateTasks(List<TaskDTO> changes, RestCallback<Void> callback) {
    JsArray<Object> array = new JsArray<>();
    for (TaskDTO change : changes) array.push(change.toJSON());
    put(PATH + "/batch", Global.JSON.stringify(array), obj -> null, callback);
  }

  public void deleteTasks(List<TaskDTO> tasks, RestCallback<Void> callback) {

    JsArray<Object> array = new JsArray<>();
    for (TaskDTO task : tasks) {
      array.push(task.toJSON());
    }
    String payload = Global.JSON.stringify(array);

    delete(
            PATH,
            payload,
            obj -> null,
            callback
    );
  }

  public void createTask(TaskDTO task, RestCallback<TaskDTO> callback) {
    post(PATH,
            Global.JSON.stringify(Js.asAny(task.toJSON())),
            result -> TaskDTO.fromJSON(
                    (JsPropertyMap<Object>) result
            ),
            callback
    );
  }

}
