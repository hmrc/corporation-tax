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
   EnqueueClobRequest, EnqueueMessageHeaderRequest, RemoveClientTrackingStatus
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
      "GW_AGENT_ID"     -> JsString(agentCode),
      "IR_CLIENT_REF"   -> JsString(utr),
      "USER_ID"         -> JsString(credentialId),
      "Service"         -> JsString("CT")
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
        clob = value.value
      )
    }
  }

  def validateMessageId(messageIdIn: Int, messageIdOut: Int): Boolean =
    if (messageIdOut < 0 || messageIdIn != messageIdOut) {
      false
    } else {
      true
    }

  private def enqueueClobRequests(
                                   requests: Seq[EnqueueClobRequest]
                                 )(implicit hc: HeaderCarrier): Future[Unit] =
    requests.foldLeft(Future.successful(())) {
      (previous, request) =>
        previous.flatMap { _ =>
          enqueueClobService.enqueueClob(request).map { response =>
            if (!validateMessageId(
              request.messageIdIn,
              response.messageID
            )) {
              throw SystemException(
                "MessageId could not be validated for Enqueue Clob responses"
              )
            }
          }
        }
    }

  
  def removeClientTracking(
                            agentCode: String,
                            utr: String,
                            credentialId: String
                          )(implicit hc: HeaderCarrier): Future[RemoveClientTrackingStatus] = {

    logger.info("Calling services for remove client tracking")

    for {
      headerResponse <-
        enqueueMessageHeaderService
          .enqueueMessageHeader(enqueueMessageHeaderRequest)

      messageId <-
        if (headerResponse.messageID < 0)
          Future.failed(SystemException("MessageId was less than 0"))
        else
          Future.successful(headerResponse.messageID)

      _ <- enqueueClobRequests(
        buildClobRequest(messageId, agentCode, utr, credentialId)
      )

      longRequest = buildLongRequest(messageId)

      longResponse <-
        enqueueLongService.postEnqueueLong(longRequest)

      result <-
        if (validateMessageId(
          longRequest.messageIdIn,
          longResponse.messageID
        ))
          Future.successful(RemoveClientTrackingStatus(true))
        else
          Future.failed(
            SystemException(
              "MessageId could not be validated for Enqueue Long responses"
            )
          )
    } yield result
  }
}
