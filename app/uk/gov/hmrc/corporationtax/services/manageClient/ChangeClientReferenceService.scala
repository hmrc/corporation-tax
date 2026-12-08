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

package uk.gov.hmrc.corporationtax.services.manageClient

import play.api.mvc.Result
import uk.gov.hmrc.corporationtax.models.{ChangeClientReferenceErrors, ClientSizeGreaterThanOne}
import uk.gov.hmrc.corporationtax.models.manageClient.{ChangeClientReferenceResponse, EnqueueClobRequest, EnqueueMessageHeaderRequest}
import uk.gov.hmrc.corporationtax.services.HasClientService
import uk.gov.hmrc.corporationtax.utils.EmptyAndZeroConstants.emptyString
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class ChangeClientReferenceService @Inject() (
  clientsByUTRService: GetClientsByUtrService,
  hasClientService: HasClientService,
  enqueueMessageHeaderService: EnqueueMessageHeaderService,
  enqueueClobService: EnqueueClobService
)(implicit ec: ExecutionContext) {

  private val enqueueMessageHeaderRequestObject = EnqueueMessageHeaderRequest(
    sender = "Portal",
    queue = "AGTAUTH",
    replyQueue = emptyString,
    correlationId = emptyString,
    filter = "UpdateAgentOwnReference"
  )

  val keyValuePairMap: Map[String, String] =
    Map("PrimaryKnownFact" -> "UTR", "Service" -> "CT")

  def changeClientReference(
    irAgentReference: String,
    credentialID: String,
    utr: String,
    agentOwnReference: String
  )(implicit hc: HeaderCarrier): Future[Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse]] = {

    for {
      clientsByUTR <- Result.from.getClientByUtr(irAgentReference, credentialID, utr)
      
      
    
    } yield {
      
    }
  }

  private def constructEnqueueClobRequestObject(messageId: Int, requestKey:String): EnqueueClobRequest =
    EnqueueClobRequest(
      messageIdIn = messageId,
      sender = "Portal",
      queue = "AGTAUTH",
      replyQueue = emptyString,
      correlationId = emptyString,
      filter = "UpdateAgentOwnReference",
      key = requestKey,
      clob = keyValuePairMap.getOrElse(requestKey, "")
    )
}
