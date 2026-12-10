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
import uk.gov.hmrc.corporationtax.services.overarching.EnqueueLongService
import uk.gov.hmrc.corporationtax.models.manageClient.{
  Enqueue, EnqueueClobRequest, EnqueueMessageHeaderRequest, RemoveClientTrackingStatus
}
import play.api.libs.json.*
import uk.gov.hmrc.corporationtax.models.overarching.EnqueueLongRequest
import uk.gov.hmrc.corporationtax.services.clientExchangeProxy.SystemException
import uk.gov.hmrc.corporationtax.utils.DateFormatter.formatter

import java.time.{Clock, LocalDateTime}
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RemoveClientTrackingService @Inject() (
  enqueueMessageHeaderService: EnqueueMessageHeaderService,
  enqueueClobService: EnqueueClobService,
  enqueueLongService: EnqueueLongService,
  clock: Clock
)(implicit ec: ExecutionContext)
    extends Logging {
  // TODO When BF39 merged, refactor bf to call removeClientTracking

  def buildLongRequest(request: EnqueueMessageHeaderRequest, messageID: Long): EnqueueLongRequest =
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

  def buildClobRequest(
    request: EnqueueMessageHeaderRequest,
    messageID: Long,
    agentCode: String,
    utr: String,
    credentialId: String
  ): Seq[EnqueueClobRequest] = {
    val clobKey: Seq[(String, JsString)] = Seq(
      "ggisDtstamp"    -> JsString(LocalDateTime.now(clock).format(formatter)),
      "messageType"    -> JsString("AGENT_AUTH_PORTAL"),
      "additionalInfo" -> JsString("Request client removal"),
      "gwAgentId"      -> JsString(agentCode),
      "irClientRef"    -> JsString(utr),
      "userId"         -> JsString(credentialId),
      "service"        -> JsString("CT")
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

  def validateMessageId(messageIdIn: Int, messageIdOut: Int): Boolean =
    if (messageIdOut < 0 || messageIdIn != messageIdOut) {
      false
    } else {
      true
    }

  // AgentCode and credentialId coming from request body and utr coming from path param from BF39
  def removeClientTracking(request: EnqueueMessageHeaderRequest, agentCode: String, utr: String, credentialId: String)(
    implicit hc: HeaderCarrier
  ): Future[RemoveClientTrackingStatus] = {
    logger.info(
      s"Calling services for sender: ${request.sender}, queue: ${request.queue}, replyQueue: ${request.replyQueue}, correlationId: ${request.correlationId} and filter: ${request.filter}"
    )

    enqueueMessageHeaderService.enqueueMessageHeader(request).flatMap { messageHeaderResponse =>
      if (messageHeaderResponse.messageID < 0) {
        throw SystemException("MessageId was less than 0")
      } else {
        val longRequest  = buildLongRequest(request, messageHeaderResponse.messageID)
        val clobRequests = buildClobRequest(request, messageHeaderResponse.messageID, agentCode, utr, credentialId)

        clobRequests
          .foldLeft(Future.successful(Seq.empty[Enqueue])) { (rawClobResponses, request) =>
            rawClobResponses.flatMap { clobResponses =>
              enqueueClobService.enqueueClob(request).flatMap { response =>
                println(validateMessageId(request.messageIdIn, response.messageID))
                if (validateMessageId(request.messageIdIn, response.messageID)) {
                  Future.successful(clobResponses :+ response)
                } else {
                  Future.failed(
                    SystemException("MessageId could not be validated for Enqueue Clob responses")
                  )
                }
              }
            }
          }
          .flatMap { _ =>
            enqueueLongService.postEnqueueLong(longRequest).map { longResponse =>
              val longStatus = validateMessageId(longRequest.messageIdIn, longResponse.messageID)
              if (longStatus) {
                RemoveClientTrackingStatus(true)
              } else {
                logger.info("RemoveClientTrackingStatus: false")
                throw SystemException("MessageId could not be validated for Enqueue Long responses")
              }
            }
          }
      }
    }
  }
}
