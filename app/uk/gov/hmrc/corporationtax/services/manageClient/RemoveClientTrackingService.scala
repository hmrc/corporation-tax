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
import uk.gov.hmrc.corporationtax.services.manageClient.{EnqueueLongService, EnqueueMessageClobService, EnqueueMessageHeaderService}
import uk.gov.hmrc.corporationtax.models.manageClient.EnqueueMessageHeaderRequest
import play.api.libs.json.*
import uk.gov.hmrc.corporationtax.models.clientExchangeProxy.ClientListDownloadStatusTransformed.Succeeded
import uk.gov.hmrc.corporationtax.services.clientExchangeProxy.SystemException

import java.time.LocalDateTime
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.Future

class RemoveClientTrackingService @Inject()(
  enqueueMessageHeaderService: EnqueueMessageHeaderService,
  enqueueClobService: EnqueueMessageClobService,
  enqueueLongService: EnqueueLongService
) extends Logging {

  def removeClientTracking(request: EnqueueMessageHeaderRequest)(implicit
    hc: HeaderCarrier
  ): Future[Enqueue] = {
    logger.info(
      s"Calling services for sender: ${request.sender}, queue: ${request.queue}, replyQueue: ${request.replyQueue}, correlationId: ${request.correlationId} and filter: ${request.filter}"
    )
    
    val clobKey: Seq[(String, JsValue)] = Seq(
      "ggisDtstamp" -> JsString(LocalDateTime.now().toString),
      "messageType" -> JsString("AGENT_AUTH_PORTAL"),
      "additionalInfo" -> JsString("Request client removal"),
      "gwAgentId" -> JsNumber(request.agentCode),
      "irClientRef" -> JsNumber(request.utr),
      "userId" -> JsNumber(request.credId),
      "service" -> JsString("CT"),
    )

    enqueueMessageHeaderService.enqueueMessageHeader(request).map { messageHeaderResponse =>
      if messageHeaderResponse.messageID < 0 {
        SystemException
        logger.error("Error: MessageId was less than 0")
      } else {
        val responses = clobKey.map { case (key, value) =>
          enqueueClobService.getEnqueueClob(request.copy(key = key, value = value))
        }

        val res = enqueueLongService.getEnqueueLong(request.copy(messageIdIn = messageId))
        if longRequest.messageIdIn == res.messageIn {
          Succeeded
        } else if messageIn < 0 || longRequest.messageIdIn != res.messageIn {
          SystemException
          logger.error("Error: MessageId was less than 0")
          Redirect(SystemErrorPage)
        }
          
      }
    }
  }
}
