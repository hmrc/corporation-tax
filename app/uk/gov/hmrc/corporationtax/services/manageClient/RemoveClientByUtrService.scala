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

import play.api.Logging
import uk.gov.hmrc.corporationtax.models.manageClient.{
  EnqueueClobRequest, EnqueueMessageHeaderRequest, RemoveClientStatus
}
import uk.gov.hmrc.corporationtax.services.HasClientService
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RemoveClientByUtrService @Inject (
  getClientByUtrService: GetClientsByUtrService,
  hasClientService: HasClientService,
  enqueueMessageHeaderService: EnqueueMessageHeaderService,
  enqueueClobService: EnqueueClobService
) extends Logging {

  def removeClientByUtr(irAgentReference: String, credentialId: String, utr: String)(implicit
    hc: HeaderCarrier,
    ec: ExecutionContext
  ): Future[RemoveClientStatus] = {
    logger.info(s"Calling RemoveClientByUtrService to retrieve RemoveClientStatus")

    for {
      clientStatusResponse    <- checkSingleClientStatus(irAgentReference, credentialId, utr)
      hasClientStatusResponse <- checkHasClientStatus(clientStatusResponse, irAgentReference, credentialId, utr)
      messageID               <- enqueueHeader()
      enqueueClobsResponse    <- enqueueClobs(messageID, irAgentReference, utr)
    } yield (clientStatusResponse, hasClientStatusResponse, enqueueClobsResponse) match
      case (true, true, true) => RemoveClientStatus(true, "Removed client by utr")
      case (_, _, _)          => RemoveClientStatus(false, "Failed to remove client by utr")
  }

  def checkSingleClientStatus(irAgentReference: String, credentialId: String, utr: String)(implicit
    headerCarrier: HeaderCarrier,
    executionContext: ExecutionContext
  ): Future[Boolean] =
    getClientByUtrService.getClientByUtr(irAgentReference, credentialId, utr).map(response => response.clientCount == 1)

  def checkHasClientStatus(clientStatus: Boolean, irAgentReference: String, credentialId: String, utr: String)(implicit
    headerCarrier: HeaderCarrier,
    executionContext: ExecutionContext
  ): Future[Boolean] =
    clientStatus match {
      case true  =>
        hasClientService.hasClient(utr.toLong, irAgentReference, credentialId).map(response => response.status)
      case false => Future.successful(false)
    }

  def enqueueHeader()(implicit
    headerCarrier: HeaderCarrier,
    executionContext: ExecutionContext
  ): Future[Long] = {
    val enqueueMessageHeaderRequest: EnqueueMessageHeaderRequest = EnqueueMessageHeaderRequest(
      sender = "Portal",
      queue = "AGTAUTH",
      replyQueue = "",
      correlationId = "",
      filter = "RemoveClient"
    )
    enqueueMessageHeaderService.enqueueMessageHeader(enqueueMessageHeaderRequest).map(response => response.messageID)
  }

  def enqueueClobs(messageId: Long, irAgentReference: String, utr: String)(implicit
    headerCarrier: HeaderCarrier,
    executionContext: ExecutionContext
  ): Future[Boolean] =
    if (messageId < 0) {
      val errorMessage: String = s"Failed to remove client by utr. messageId was less than 0"
      logger.error(errorMessage)
      throw new RuntimeException(errorMessage)
    } else {
      val enqueueClobRequests: List[EnqueueClobRequest] =
        getListOfClobRequests(messageId, irAgentReference, utr)

      for (enqueueClobRequest <- enqueueClobRequests)
        enqueueClobService.enqueueClob(enqueueClobRequest).map { clobResponse =>
          val messageIdOut: Int = clobResponse.messageID

          if (messageIdOut < 0) {
            val errorMessage: String = s"Failed to remove client by utr. messageIdOut was less than 0"
            logger.error(errorMessage)
            throw new RuntimeException(errorMessage)
          } else if (messageIdOut != messageId) {
            val errorMessage: String =
              s"Failed to remove client by utr. messageIdIn did not match messageIdOut"
            logger.error(errorMessage)
            throw new RuntimeException(errorMessage)
          } else {
            Future.successful(true)
          }
        }
      Future.successful(true)
    }

  def getListOfClobRequests(messageId: Long, irAgentReference: String, utr: String): List[EnqueueClobRequest] =
    List(
      EnqueueClobRequest(
        messageIdIn = messageId.toInt,
        sender = "Portal",
        queue = "AGTAUTH",
        replyQueue = "",
        correlationId = "",
        filter = "RemoveClient",
        key = "IRAgentID",
        clob = irAgentReference
      ),
      EnqueueClobRequest(
        messageIdIn = messageId.toInt,
        sender = "Portal",
        queue = "AGTAUTH",
        replyQueue = "",
        correlationId = "",
        filter = "RemoveClient",
        key = "Service",
        clob = "CT"
      ),
      EnqueueClobRequest(
        messageIdIn = messageId.toInt,
        sender = "Portal",
        queue = "AGTAUTH",
        replyQueue = "",
        correlationId = "",
        filter = "RemoveClient",
        key = "UTR",
        clob = utr
      )
    )
}
