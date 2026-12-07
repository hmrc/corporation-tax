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
import uk.gov.hmrc.corporationtax.connectors.manageClient.EnqueueClobConnector
import uk.gov.hmrc.corporationtax.models.manageClient.{Enqueue, EnqueueClobRequest}
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.Future

class EnqueueClobServiceSpec extends AnyFreeSpec with Matchers with ScalaFutures with MockitoSugar {

  private trait Setup {
    implicit val hc: HeaderCarrier = HeaderCarrier()

    val mockConnector: EnqueueClobConnector = mock[EnqueueClobConnector]

    val service = new EnqueueClobService(mockConnector)

    val request = EnqueueClobRequest(
      messageIdIn = -1,
      sender = "Portal",
      queue = "AGTAUTH",
      replyQueue = "",
      correlationId = "",
      filter = "RemoveClient",
      key = "IRAgentID",
      clob = "123456789"
    )

    val response = Enqueue(messageID = 12345)
  }

  "EnqueueClobService" - {

    "must return Enqueue when the connector succeeds" in new Setup {
      when(mockConnector.enqueueClob(request)(hc))
        .thenReturn(Future.successful(response))

      val result: Enqueue =
        service.enqueueClob(request).futureValue

      result mustBe response

      verify(mockConnector, times(1)).enqueueClob(request)(hc)
    }

    "must propagate an exception when the connector fails" in new Setup {
      val exception = new RuntimeException("Failure from Connector")

      when(mockConnector.enqueueClob(request)(hc))
        .thenReturn(Future.failed(exception))

      val result: Throwable =
        service.enqueueClob(request).failed.futureValue

      result mustBe exception

      verify(mockConnector, times(1)).enqueueClob(request)(hc)
    }
  }
}
