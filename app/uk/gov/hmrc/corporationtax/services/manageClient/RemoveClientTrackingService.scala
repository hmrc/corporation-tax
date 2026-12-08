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
import uk.gov.hmrc.corporationtax.services.manageClient.{EnqueueMessageClobService, EnqueueMessageHeaderService}
import uk.gov.hmrc.corporationtax.services.overarching.EnqueueLongService
import uk.gov.hmrc.corporationtax.models.manageClient.{EnqueueClobRequest, EnqueueMessageHeaderRequest, EnqueueMessageHeaderResponse, EnqueueRequest, RemoveClientTrackingStatus}
import play.api.libs.json.*
import uk.gov.hmrc.corporationtax.models.clientExchangeProxy.ClientListDownloadStatusTransformed.Succeeded
import uk.gov.hmrc.corporationtax.models.overarching.{Enqueue, EnqueueLongRequest}
import uk.gov.hmrc.corporationtax.services.clientExchangeProxy.SystemException

import java.time.LocalDateTime
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RemoveClientTrackingService @Inject()(
  enqueueMessageHeaderService: EnqueueMessageHeaderService,
  enqueueClobService: EnqueueMessageClobService,
  enqueueLongService: EnqueueLongService
)(implicit
  ec: ExecutionContext) extends Logging {

  def buildLongRequest(request: EnqueueMessageHeaderRequest, messageID: Long): EnqueueLongRequest = {
    EnqueueLongRequest(
      messageID.toInt,
      request.sender,
      request.queue,
      request.replyQueue,
      request.correlationId,
      request.filter,
      key = "EVENT_TYPE",
      dataType = 1,
      numberValue = 1010
    )
  }

  def buildClobRequest(request: EnqueueMessageHeaderRequest, messageID: Long): Seq[EnqueueClobRequest] = {
    val clobKey: Seq[(String, JsValue)] = Seq(
      "ggisDtstamp" -> JsString(LocalDateTime.now().toString),
      "messageType" -> JsString("AGENT_AUTH_PORTAL"),
      "additionalInfo" -> JsString("Request client removal"),
      "gwAgentId" -> JsNumber(request.agentCode),
      "irClientRef" -> JsNumber(request.utr),
      "userId" -> JsNumber(request.credId),
      "service" -> JsString("CT"),
    )

    clobKey.map { case (key, value) =>
      EnqueueClobRequest(
        messageID.toInt,
        request.sender,
        request.queue,
        request.replyQueue,
        request.correlationId,
        request.filter,
        key = key,
        clob = value.toString
      )
    }
  }

  def removeClientTracking(request: EnqueueMessageHeaderRequest)(implicit
    hc: HeaderCarrier
  ): Future[RemoveClientTrackingStatus] = {
    logger.info(
      s"Calling services for sender: ${request.sender}, queue: ${request.queue}, replyQueue: ${request.replyQueue}, correlationId: ${request.correlationId} and filter: ${request.filter}"
    )

    enqueueMessageHeaderService.enqueueMessageHeader(request).map { messageHeaderResponse =>
      if (messageHeaderResponse.messageID < 0) {
        throw SystemException("MessageId was less than 0")
      } else {
        val clobRequests = buildClobRequest(request, messageHeaderResponse.messageID)
        enqueueClobService.getEnqueueClob(clobRequests)

        val longRequest = buildLongRequest(request, messageHeaderResponse.messageID)
        enqueueLongService.postEnqueueLong(longRequest).map { longResponse =>
          if (longRequest.messageIdIn == longResponse.messageID) {
            return true
          } else if (longRequest.messageIdIn < 0 || longRequest.messageIdIn != longResponse.messageID) {
            throw SystemException("MessageId was less than 0")
            return false
          }
        }
      }
    }
  }
}
