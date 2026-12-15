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
  EnqueueClobRequest, EnqueueMessageHeaderRequest, EnqueueMessageHeaderResponse, RemoveClientStatus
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

    getClientByUtrService.getClientByUtr(irAgentReference, credentialId, utr).map(getClientByUtrResponse =>
      if (getClientByUtrResponse.clientCount == 1) {
        hasClientService.hasClient(utr.toLong, irAgentReference, credentialId).map(hasClientResponse =>
          if (hasClientResponse.status) {
            Future.successful(sendEnqueueMessageHeaderRequest(irAgentReference, credentialId, utr))
          } else {
            val errorMessage: String = s"Failed to remove client by utr. hasClient status was false"
            logger.error(errorMessage)
            RemoveClientStatus(false, errorMessage)
            throw new RuntimeException(errorMessage)
          }
        )
      } else {
        val errorMessage: String = s"Failed to remove client by utr. clientCount was not equal to 1"
        logger.error(errorMessage)
        RemoveClientStatus(false, errorMessage)
        throw new RuntimeException(errorMessage)
      }
    )
    Future.successful(RemoveClientStatus(true, "Removed Client"))
  }

  def sendEnqueueMessageHeaderRequest(irAgentReference: String, credentialId: String, utr: String)(implicit headerCarrier: HeaderCarrier, executionContext: ExecutionContext): Future[RemoveClientStatus] = {
    val enqueueMessageHeaderRequest: EnqueueMessageHeaderRequest = EnqueueMessageHeaderRequest(
      sender = "Portal",
      queue = "AGTAUTH",
      replyQueue = "",
      correlationId = "",
      filter = "RemoveClient"
    )

    enqueueMessageHeaderService.enqueueMessageHeader(enqueueMessageHeaderRequest).map { response =>
      val enqueueMessageHeaderResponse = EnqueueMessageHeaderResponse(messageID = response.messageID)
      logger.info(s"Sent request to Enqueue Message Header")

      val messageIdIn: Int = enqueueMessageHeaderResponse.messageID.toInt

      if (messageIdIn < 0) {
        val errorMessage: String = s"Failed to remove client by utr. messageId was less than 0"
        logger.error(errorMessage)
        RemoveClientStatus(false, errorMessage)
        throw new RuntimeException(errorMessage)
      } else {
        val enqueueClobRequests: List[EnqueueClobRequest] =
          getListOfClobRequests(messageIdIn, irAgentReference, utr)

        for (enqueueClobRequest <- enqueueClobRequests)
          enqueueClobService.enqueueClob(enqueueClobRequest).map { clobResponse =>
            val messageIdOut: Int = clobResponse.messageID

            if (messageIdOut < 0) {
              val errorMessage: String = s"Failed to remove client by utr. messageIdOut was less than 0"
              logger.error(errorMessage)
              throw new RuntimeException(errorMessage)
            } else if (messageIdOut != messageIdIn) {
              val errorMessage: String =
                s"Failed to remove client by utr. messageIdIn did not match messageIdOut"
              logger.error(errorMessage)
              throw new RuntimeException(errorMessage)
            } else {
              Future.successful(RemoveClientStatus(true, "Removed Client"))
            }
          }
        Future.successful(RemoveClientStatus(true, "Removed Client"))
      }
    }
    Future.successful(RemoveClientStatus(true, "Removed Client"))
  }

  def getListOfClobRequests(messageIdIn: Int, irAgentReference: String, utr: String): List[EnqueueClobRequest] =
    List(
      EnqueueClobRequest(
        messageIdIn = messageIdIn,
        sender = "Portal",
        queue = "AGTAUTH",
        replyQueue = "",
        correlationId = "",
        filter = "RemoveClient",
        key = "IRAgentID",
        clob = irAgentReference
      ),
      EnqueueClobRequest(
        messageIdIn = messageIdIn,
        sender = "Portal",
        queue = "AGTAUTH",
        replyQueue = "",
        correlationId = "",
        filter = "RemoveClient",
        key = "Service",
        clob = "CT"
      ),
      EnqueueClobRequest(
        messageIdIn = messageIdIn,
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
