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

import org.mockito.Mockito
import org.mockito.Mockito.{times, verify, when}
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers.mustBe
import org.scalatest.matchers.should.Matchers
import org.scalatestplus.mockito.MockitoSugar
import org.scalatestplus.mockito.MockitoSugar.mock
import uk.gov.hmrc.corporationtax.connectors.manageClient.EnqueueMessageHeaderConnector
import uk.gov.hmrc.corporationtax.models.manageClient.{EnqueueMessageHeaderRequest, EnqueueMessageHeaderResponse}
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.Future

class EnqueueMessageHeaderServiceSpec extends AnyFreeSpec with Matchers with ScalaFutures with MockitoSugar {

  private trait Setup {
    implicit val hc: HeaderCarrier = HeaderCarrier()

    val mockConnector: EnqueueMessageHeaderConnector = mock[EnqueueMessageHeaderConnector]

    val service = new EnqueueMessageHeaderService(mockConnector)

    val request = EnqueueMessageHeaderRequest(
      sender = "Portal",
      queue = "AGTAUTH",
      replyQueue = "",
      correlationId = "",
      filter = "RemoveClient"
    )

    val response = EnqueueMessageHeaderResponse(messageID = 12345L)
  }

  "EnqueueMessageHeaderService" - {

    "must return EnqueueMessageHeaderResponse when the connector succeeds" in new Setup {
      when(mockConnector.enqueueMessageHeader(request)(hc))
        .thenReturn(Future.successful(response))

      val result: EnqueueMessageHeaderResponse =
        service.enqueueMessageHeader(request).futureValue

      result mustBe response

      verify(mockConnector, times(1)).enqueueMessageHeader(request)(hc)
    }

    "must propagate an exception when the connector fails" in new Setup {
      val exception = new RuntimeException("Failure from Connector")

      when(mockConnector.enqueueMessageHeader(request)(hc))
        .thenReturn(Future.failed(exception))

      val result: Throwable =
        service.enqueueMessageHeader(request).failed.futureValue

      result mustBe exception

      verify(mockConnector, times(1)).enqueueMessageHeader(request)(hc)
    }
  }
}
