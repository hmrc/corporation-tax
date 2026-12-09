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

package uk.gov.hmrc.corporationtax.helpers.manageClient

import uk.gov.hmrc.corporationtax.models.manageClient.{
  EnqueueClobRequest, EnqueueMessageHeaderRequest, EnqueueMessageHeaderResponse, RemoveClientTrackingStatus
}
import uk.gov.hmrc.corporationtax.models.overarching.EnqueueLongRequest
import uk.gov.hmrc.corporationtax.models.manageClient.Enqueue as EnqueueClob
import uk.gov.hmrc.corporationtax.models.overarching.Enqueue as EnqueueLong

import java.time.{Clock, Instant, ZoneId}

trait RemoveClientTrackingHelper {

  val agentCode    = "agentCode1"
  val utr          = "utr1"
  val credentialId = "credentialId1"

  val trueStatus: RemoveClientTrackingStatus = RemoveClientTrackingStatus(
    removeClientTracking = true
  )

  val fixedClock = Clock.fixed(
    Instant.parse("2026-12-08T15:52:31.858Z"),
    ZoneId.of("UTC")
  )

  val enqueueLong: EnqueueLong = EnqueueLong(
    messageID = 12345
  )

  val enqueueClob: EnqueueClob = EnqueueClob(
    messageID = 12345
  )

  val enqueueMessageHeader: EnqueueMessageHeaderResponse = EnqueueMessageHeaderResponse(
    messageID = 12345
  )

  val enqueueMessageHeaderRequest = EnqueueMessageHeaderRequest(
    sender = "sender1",
    queue = "queue1",
    replyQueue = "replyQueue1",
    correlationId = "correlationId1",
    filter = "filter1"
  )

  val enqueueLongRequest = EnqueueLongRequest(
    messageIdIn = 12345,
    sender = "sender1",
    queue = "queue1",
    replyQueue = "replyQueue1",
    correlationId = "correlationId1",
    filter = "filter1",
    key = "EVENT_TYPE",
    dataType = 1,
    numberValue = 1010
  )

  val enqueueClobRequests: Seq[EnqueueClobRequest] =
    Seq(
      EnqueueClobRequest(
        messageIdIn = 12345,
        sender = "sender1",
        queue = "queue1",
        replyQueue = "replyQueue1",
        correlationId = "correlationId1",
        filter = "filter1",
        key = "ggisDtstamp",
        clob = "20261208 155231858"
      ),
      EnqueueClobRequest(
        messageIdIn = 12345,
        sender = "sender1",
        queue = "queue1",
        replyQueue = "replyQueue1",
        correlationId = "correlationId1",
        filter = "filter1",
        key = "messageType",
        clob = "AGENT_AUTH_PORTAL"
      ),
      EnqueueClobRequest(
        messageIdIn = 12345,
        sender = "sender1",
        queue = "queue1",
        replyQueue = "replyQueue1",
        correlationId = "correlationId1",
        filter = "filter1",
        key = "additionalInfo",
        clob = "Request client removal"
      ),
      EnqueueClobRequest(
        messageIdIn = 12345,
        sender = "sender1",
        queue = "queue1",
        replyQueue = "replyQueue1",
        correlationId = "correlationId1",
        filter = "filter1",
        key = "gwAgentId",
        clob = "request.agentCode"
      ),
      EnqueueClobRequest(
        messageIdIn = 12345,
        sender = "sender1",
        queue = "queue1",
        replyQueue = "replyQueue1",
        correlationId = "correlationId1",
        filter = "filter1",
        key = "irClientRef",
        clob = "request.utr"
      ),
      EnqueueClobRequest(
        messageIdIn = 12345,
        sender = "sender1",
        queue = "queue1",
        replyQueue = "replyQueue1",
        correlationId = "correlationId1",
        filter = "filter1",
        key = "userId",
        clob = "request.credId"
      )
    )
}
