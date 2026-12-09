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
import org.mockito.Mockito.{times, verify, when}
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar
import play.api.mvc.ControllerComponents
import play.api.test.Helpers.stubControllerComponents
import uk.gov.hmrc.corporationtax.models.HasClientResponse
import uk.gov.hmrc.corporationtax.models.manageClient.{
  AllClients, ClientList, Enqueue, EnqueueMessageHeaderResponse, RemoveClientStatus
}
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

    val removeClientStatusSuccess: RemoveClientStatus         = RemoveClientStatus(true, "Removed client by utr")
    val removeClientStatusFailed: RemoveClientStatus          = RemoveClientStatus(false, "Failed to remove client by utr")
    val removeClientStatusExceptionMessage: String            = "Failed to remove client. messageId was less than 0."
    val removeClientStatusClientCountExceptionMessage: String =
      "Failed to remove client. Either clientCount was not equal to 1 or it did not have any clients."

    val irAgentReference = "SN003"
    val credentialId     = "637763"
    val utr              = "1234567890"
    val utrInvalid       = "100000"

    val singleClient: AllClients = AllClients(
      clientCount = 1,
      clientList = List(
        ClientList(
          utr = "1234567890",
          companyRegNo = Some("01234567"),
          companyName = "ABC Limited",
          agentOwnRef = Some("AGENT001")
        )
      ),
      clientNameStartChars = List("A")
    )

    val hasClientResponse: HasClientResponse = HasClientResponse(status = true)

    val enqueueMessageHeaderResponse: EnqueueMessageHeaderResponse      = EnqueueMessageHeaderResponse(messageID = 12345L)
    val enqueueMessageHeaderErrorResponse: EnqueueMessageHeaderResponse =
      EnqueueMessageHeaderResponse(messageID = -10000L)
    val enqueueResponse: Enqueue                                        = Enqueue(messageID = 12345)
    val enqueueErrorResponse: Enqueue                                   = Enqueue(messageID = -1)
  }

  "RemoveClientByUtrService.removeClientByUtr" should {

    "removed client successfully" in new BaseSetup {
      when(mockGetClientsByUtrService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(singleClient))
      when(mockHasClientService.hasClient(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(hasClientResponse))
      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueMessageHeaderResponse))
      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueResponse))

      val result: RemoveClientStatus =
        removeClientByUtrService.removeClientByUtr(irAgentReference, credentialId, utr).futureValue

      result shouldBe RemoveClientStatus(true, "Removed client by utr")

      verify(mockGetClientsByUtrService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
      verify(mockHasClientService, times(1)).hasClient(any(), any(), any())(any[HeaderCarrier])
      verify(mockEnqueueMessageHeaderService, times(1)).enqueueMessageHeader(any())(any[HeaderCarrier])
      verify(mockEnqueueClobService, times(3)).enqueueClob(any())(any[HeaderCarrier])
    }

    "failed to remove client, clientCount is more than 0" in new BaseSetup {
      when(mockGetClientsByUtrService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(
          Future.failed(
            new RuntimeException(
              "Failed to remove client. Either clientCount was not equal to 1 or it did not have any clients."
            )
          )
        )

      val ex: RuntimeException = intercept[RuntimeException] {
        removeClientByUtrService.removeClientByUtr(irAgentReference, credentialId, utrInvalid).futureValue
      }

      ex.getMessage should include(
        "Failed to remove client. Either clientCount was not equal to 1 or it did not have any clients."
      )
    }

    "failed to remove client, messageId was less than 0 error" in new BaseSetup {
      when(mockGetClientsByUtrService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("Failed to remove client. messageId was less than 0.")))

      val ex: RuntimeException = intercept[RuntimeException] {
        removeClientByUtrService.removeClientByUtr(irAgentReference, credentialId, utr).futureValue
      }

      ex.getMessage should include("Failed to remove client. messageId was less than 0.")
    }

    "propagate any errors or exceptions from service" in new BaseSetup {
      when(mockGetClientsByUtrService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(
          Future.failed(
            new RuntimeException(
              "Failed to remove client. Either clientCount was not equal to 1 or it did not have any clients."
            )
          )
        )

      val ex: RuntimeException = intercept[RuntimeException] {
        removeClientByUtrService.removeClientByUtr(irAgentReference, credentialId, utrInvalid).futureValue
      }

      ex.getMessage should include(removeClientStatusClientCountExceptionMessage)
    }
  }
}
