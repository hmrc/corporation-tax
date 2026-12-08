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
  Enqueue, EnqueueClobRequest, EnqueueMessageHeaderRequest, EnqueueMessageHeaderResponse, RemoveClientStatus
}
import uk.gov.hmrc.corporationtax.services.HasClientService
import uk.gov.hmrc.corporationtax.services.manageClient.EnqueueMessageHeaderService
import uk.gov.hmrc.corporationtax.services.manageClient.EnqueueClobService
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RemoveClientByUtrService @Inject (
  getClientByUtrService: GetClientsByUtrService,
  hasClientService: HasClientService,
  enqueueMessageHeaderService: EnqueueMessageHeaderService,
  enqueueClobService: EnqueueClobService
)()(implicit ec: ExecutionContext)
    extends Logging {

  def removeClientByUtr(irAgentReference: String, credentialId: String, utr: String)(implicit
    hc: HeaderCarrier,
    ec: ExecutionContext
  ): Future[RemoveClientStatus] = {
    logger.info(
      s"Calling GetClientByUtrRdsProxyConnector to retrieve AllClients: utr:$utr"
    )
    for {
      clientDetails <- getClientByUtrService.getClientByUtr(irAgentReference, credentialId, utr)
      hasClient     <- hasClientService.hasClient(utr.toLong, irAgentReference, credentialId)
    } yield
      if (clientDetails.clientCount == 1 && hasClient.status) {
        val enqueueMessageHeaderRequest: EnqueueMessageHeaderRequest = EnqueueMessageHeaderRequest(
          sender = "Portal",
          queue = "AGTAUTH",
          replyQueue = "",
          correlationId = "",
          filter = "RemoveClient"
        )

        enqueueMessageHeaderService.enqueueMessageHeader(enqueueMessageHeaderRequest).map { response =>
          val enqueueMessageHeaderResponse = EnqueueMessageHeaderResponse(messageID = response.messageID)
          logger.info(s"Sent request to Enqueue Message Header: utr:$utr")

          val messageIdIn: Int = enqueueMessageHeaderResponse.messageID.toInt

          if (messageIdIn < 0) {
            val errorMessage: String = "Failed to remove client. messageId was less than 0. utr: $utr"
            logger.error(errorMessage)
            RemoveClientStatus(false, errorMessage)
            throw new RuntimeException(errorMessage)
          } else {
            
            val enqueueClobRequests: List[EnqueueClobRequest] = getListOfClobRequests(messageIdIn, irAgentReference, utr)

            for (enqueueClobRequest <- enqueueClobRequests) {
              val clobResponse: Future[Enqueue] = enqueueClobService.enqueueClob(enqueueClobRequest)
              val messageIdOut: Int             = clobResponse.flatMap(item => item.messageID)

              if (messageIdOut < 0) {
                val errorMessage: String = "Failed to remove client. messageIdOut was less than 0. utr: $utr"
                logger.error(errorMessage)
                throw new RuntimeException(errorMessage)
              } else if (messageIdOut != messageIdIn) {
                val errorMessage: String = "Failed to remove client. messageIdIn did not match messageIdOut. utr: $utr"
                logger.error(errorMessage)
                throw new RuntimeException(errorMessage)
              }
            }
            RemoveClientStatus(true, "Removed Client")
          }
        }
      } else {
        val errorMessage: String =
          "Failed to remove client. Either clientCount was not equal to 1 or it did not have any clients. utr: $utr"
        logger.error(errorMessage)
        throw new RuntimeException(errorMessage)
      }
  }

  def getListOfClobRequests(messageIdIn: Int, irAgentReference: String, utr: String): List[EnqueueClobRequest] = {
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

}
