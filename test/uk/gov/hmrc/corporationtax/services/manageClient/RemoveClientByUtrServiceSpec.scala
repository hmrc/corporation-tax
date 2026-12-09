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

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, when}
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar
import play.api.mvc.ControllerComponents
import play.api.test.Helpers.stubControllerComponents
import uk.gov.hmrc.corporationtax.models.manageClient.RemoveClientStatus
import uk.gov.hmrc.corporationtax.services.HasClientService
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class RemoveClientByUtrServiceSpec extends AnyWordSpec with Matchers with ScalaFutures with MockitoSugar {

  private trait BaseSetup {
    implicit val hc: HeaderCarrier = HeaderCarrier()

    private val cc: ControllerComponents = stubControllerComponents()
    implicit val ec: ExecutionContext    = cc.executionContext

    val mockGetClientsByUtrService: GetClientsByUtrService           = mock[GetClientsByUtrService]
    val mockHasClientService: HasClientService                       = mock[HasClientService]
    val mockEnqueueMessageHeaderService: EnqueueMessageHeaderService = mock[EnqueueMessageHeaderService]
    val mockEnqueueClobService: EnqueueClobService                   = mock[EnqueueClobService]

    val removeClientByUtrService = new RemoveClientByUtrService(
      mockGetClientsByUtrService,
      mockHasClientService,
      mockEnqueueMessageHeaderService,
      mockEnqueueClobService
    )

    val removeClientStatusSuccess: RemoveClientStatus = RemoveClientStatus(true, "Removed client by utr")
    val removeClientStatusFailed: RemoveClientStatus  = RemoveClientStatus(false, "Failed to remove client by utr")
    val removeClientStatusExceptionMessage: String    = "Failed to remove client. messageId was less than 0."
    val noResponse: RemoveClientStatus                = RemoveClientStatus(false, "")

    val irAgentReference = "SN003"
    val credentialId     = "637763"
    val utr              = "HX7373"
  }

  "RemoveClientByUtrService.removeClientByUtr" should {

    "removed client successfully" in new BaseSetup {
      when(removeClientByUtrService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier], any[ExecutionContext]))
        .thenReturn(Future.successful(removeClientStatusSuccess))

      val result: RemoveClientStatus =
        removeClientByUtrService.removeClientByUtr(irAgentReference, credentialId, utr).futureValue

      result shouldBe RemoveClientStatus(true, "Removed client by utr")

      verify(removeClientByUtrService).removeClientByUtr(any(), any(), any())(any[HeaderCarrier], any[ExecutionContext])
    }

    "failed to remove client" in new BaseSetup {
      when(removeClientByUtrService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier], any[ExecutionContext]))
        .thenReturn(Future.successful(removeClientStatusFailed))

      val result: RemoveClientStatus =
        removeClientByUtrService.removeClientByUtr(irAgentReference, credentialId, utr).futureValue

      result shouldBe RemoveClientStatus(false, "Failed to remove client by utr")
    }

    "failed to remove client, messageId was less than error" in new BaseSetup {

      when(removeClientByUtrService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier], any[ExecutionContext]))
        .thenReturn(Future.failed(new RuntimeException(removeClientStatusExceptionMessage)))

      val result: RemoveClientStatus =
        removeClientByUtrService.removeClientByUtr(irAgentReference, credentialId, utr).futureValue

      result shouldBe RemoveClientStatus(false, "Failed to remove client. messageId was less than 0.")
    }

    "propagate any errors or exceptions from service" in new BaseSetup {
      when(removeClientByUtrService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier], any[ExecutionContext]))
        .thenReturn(Future.failed(new RuntimeException(removeClientStatusExceptionMessage)))

      val ex: RuntimeException = intercept[RuntimeException] {
        removeClientByUtrService.removeClientByUtr(irAgentReference, credentialId, utr).futureValue
      }

      ex.getMessage should include(removeClientStatusExceptionMessage)
    }
  }
}
