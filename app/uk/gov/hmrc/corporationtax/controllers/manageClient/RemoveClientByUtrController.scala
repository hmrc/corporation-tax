/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.corporationtax.controllers.manageClient

import play.api.Logging
import play.api.libs.json.{JsError, JsValue, Json}
import play.api.mvc.{Action, AnyContent, ControllerComponents}
import uk.gov.hmrc.corporationtax.controllers.actions.IdentifierAction
import uk.gov.hmrc.corporationtax.services.manageClient.RemoveClientByUtrService
import uk.gov.hmrc.http.UpstreamErrorResponse
import uk.gov.hmrc.play.bootstrap.backend.controller.BackendController
import uk.gov.hmrc.corporationtax.models.manageClient.RemoveClientRequest

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RemoveClientByUtrController @Inject() (
  cc: ControllerComponents,
  auth: IdentifierAction,
  service: RemoveClientByUtrService
)(implicit ec: ExecutionContext)
    extends BackendController(cc)
    with Logging {

  def removeClientByUtr(): Action[AnyContent] = auth.async { implicit request =>
    (request.irAgentReference, request.credentialId) match {
      case (Some(irAgentReference), credentialId) =>
        
        if (!request.hasBody) {
          logger.info("Request does not have no body")
          Future.successful(
            BadRequest(
              Json.obj(
                "message" -> "Request does not have no body"
              )
            )
          )
        }
        
        logger.info("Successfully retrieved agentReference and credentialId")

        val removeClientRequest : RemoveClientRequest = RemoveClientRequest.toRemoveClientRequest(request.body.asJson)
        
        service
          .removeClientByUtr(irAgentReference, credentialId, removeClientRequest.utr)
          .map { response =>
            Ok(Json.toJson(response))
          }
          .recover {
            case u: UpstreamErrorResponse =>
              logger.error("Error response from Upstream", u)
              Status(u.statusCode)(Json.obj("message" -> u.message))
            case t: Throwable             =>
              logger.error("Error while removing client", t)
              InternalServerError(Json.obj("error" -> "Failed to remove client"))
          }
      case _                                      =>
        logger.info("Failed to retrieve agentReference or credentialId")
        Future.successful(
          BadRequest(
            Json.obj(
              "message" -> "Request could not be processed: the IR agent reference and/or credential ID is missing from the authenticated session"
            )
          )
        )

    }

  }
}
