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

  val enqueueMessageHeaderRequest = EnqueueMessageHeaderRequest(
    sender = "Portal",
    queue = "Tracking",
    replyQueue = "",
    correlationId = "",
    filter = "AGENTAUTH"
  )

  def buildLongRequest(messageID: Long): EnqueueLongRequest =
    EnqueueLongRequest(
      messageID.toInt,
      sender = "Portal",
      queue = "Tracking",
      replyQueue = "",
      correlationId = "",
      filter = "AGENTAUTH",
      key = "EVENT_TYPE",
      dataType = 1,
      numberValue = 1010
    )

  def buildClobRequest(
    messageID: Long,
    agentCode: String,
    utr: String,
    credentialId: String
  ): Seq[EnqueueClobRequest] = {
    val clobKey: Seq[(String, JsString)] = Seq(
      "GGIS_DTSTAMP"    -> JsString(LocalDateTime.now(clock).format(formatter)),
      "MESSAGE_TYPE"    -> JsString("AGENT_AUTH_PORTAL"),
      "ADDITIONAL_INFO" -> JsString("Request client removal"),
      "GW_AGENT_ID"      -> JsString(agentCode),
      "IR_CLIENT_REF"    -> JsString(utr),
      "USER_ID"         -> JsString(credentialId),
      "Service"        -> JsString("CT")
    )

    clobKey.map { case (key, value) =>
      EnqueueClobRequest(
        messageID.toInt,
        sender = "Portal",
        queue = "Tracking",
        replyQueue = "",
        correlationId = "",
        filter = "AGENTAUTH",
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
  def removeClientTracking(agentCode: String, utr: String, credentialId: String)(implicit
    hc: HeaderCarrier
  ): Future[RemoveClientTrackingStatus] = {
    logger.info(
      s"Calling services for sender: ${enqueueMessageHeaderRequest.sender}, queue: ${enqueueMessageHeaderRequest.queue}, replyQueue: ${enqueueMessageHeaderRequest.replyQueue}, correlationId: ${enqueueMessageHeaderRequest.correlationId} and filter: ${enqueueMessageHeaderRequest.filter}"
    )

    enqueueMessageHeaderService.enqueueMessageHeader(enqueueMessageHeaderRequest).flatMap { messageHeaderResponse =>
      if (messageHeaderResponse.messageID < 0) {
        throw SystemException("MessageId was less than 0")
      } else {
        val longRequest  = buildLongRequest(messageHeaderResponse.messageID)
        val clobRequests = buildClobRequest(messageHeaderResponse.messageID, agentCode, utr, credentialId)

        clobRequests
          .foldLeft(Future.successful(Seq.empty[Enqueue])) { (rawClobResponses, request) =>
            rawClobResponses.flatMap { clobResponses =>
              enqueueClobService.enqueueClob(request).flatMap { response =>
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
