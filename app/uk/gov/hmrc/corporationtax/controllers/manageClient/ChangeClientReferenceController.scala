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
import play.api.libs.json.Json
import play.api.mvc.{Action, AnyContent, ControllerComponents}
import uk.gov.hmrc.corporationtax.controllers.actions.IdentifierAction
import uk.gov.hmrc.corporationtax.models.{ClientSizeGreaterThanOneError, EmptyClientError, HasNoClientErrors}
import uk.gov.hmrc.corporationtax.services.manageClient.ChangeClientReferenceService
import uk.gov.hmrc.http.UpstreamErrorResponse
import uk.gov.hmrc.play.bootstrap.backend.controller.BackendController

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class ChangeClientReferenceController @Inject() (
  cc: ControllerComponents,
  authorise: IdentifierAction,
  service: ChangeClientReferenceService
)(implicit ec: ExecutionContext)
    extends BackendController(cc)
    with Logging {

  def changeClientReference(utr: String, agentOwnReference: String): Action[AnyContent] = authorise.async {
    implicit request =>
      (request.irAgentReference, request.credentialId) match {
        case (Some(irAgentReference), credentialId) =>
          service
            .changeClientReference(irAgentReference, credentialId, utr, agentOwnReference)
            .map {
              case Left(error: HasNoClientErrors) =>
                logger.error(s"Cannot access the client : ${error.message}")
                Forbidden(Json.obj("error" -> error.message))

              case Left(error: ClientSizeGreaterThanOneError) =>
                logger.error(s"Multiple clients found: ${error.message}")
                Conflict(Json.obj("error" -> error.message))

              case Left(error: EmptyClientError) =>
                logger.error(s"No clients found: ${error.message}")
                Conflict(Json.obj("error" -> error.message))

              case Right(value) =>
                logger.info(s"ClientReference changed successfully")
                Ok(Json.toJson(value))
            }
            .recover {
              case u: UpstreamErrorResponse =>
                logger.error("Error response from Upstream while changing client reference", u)
                Status(u.statusCode)(Json.obj("error" -> u.message))

              case t: Throwable =>
                logger.error("Error while changing client Reference", t)
                InternalServerError(Json.obj("error" -> "Error while changing client Reference"))
            }
        case _                                      =>
          Future.successful(BadRequest(Json.obj("error" -> "IRAgentReference not found or credential Id not found")))
      }
  }

}
