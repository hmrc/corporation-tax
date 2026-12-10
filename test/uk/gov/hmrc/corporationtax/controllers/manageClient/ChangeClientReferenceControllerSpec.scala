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

package uk.gov.hmrc.corporationtax.controllers.manageClient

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

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar.mock
import play.api.http.Status
import play.api.http.Status.*
import play.api.libs.json.Json
import play.api.mvc.{AnyContentAsEmpty, Result}
import play.api.test.Helpers.{contentAsJson, status}
import play.api.test.{FakeRequest, Helpers}
import uk.gov.hmrc.corporationtax.controllers.base.SpecBase
import uk.gov.hmrc.corporationtax.models.manageClient.ChangeClientReferenceResponse
import uk.gov.hmrc.corporationtax.models.{ClientSizeGreaterThanOne, HasNoClientErrors}
import uk.gov.hmrc.corporationtax.services.clientExchangeProxy.SystemException
import uk.gov.hmrc.corporationtax.services.manageClient.ChangeClientReferenceService
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}

import scala.concurrent.{ExecutionContext, Future}

class ChangeClientReferenceControllerSpec extends SpecBase {

  private trait Setup {
    val mockService: ChangeClientReferenceService = mock[ChangeClientReferenceService]

    val cc                            = Helpers.stubControllerComponents()
    implicit val ec: ExecutionContext = cc.executionContext

    val utr = "123456"

    val agentOwnReference = "92837273"

    val fakeRequest: FakeRequest[AnyContentAsEmpty.type] = FakeRequest("POST", "/change-client-reference")
    val controller                                       = new ChangeClientReferenceController(
      Helpers.stubControllerComponents(),
      fakeIdentifierAction,
      mockService
    )

  }

  "POST /changeClientReference" should {

    "when irAgentReference is found in the request" should {

      "return 200: OK and a successful response when ChangeClientReferenceService returns Right(ChangeClientReferenceResponse)" in new Setup {
        val changeClientReferenceResponse: ChangeClientReferenceResponse =
          ChangeClientReferenceResponse(changeStatus = true)

        when(mockService.changeClientReference(any(), any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.successful(Right(changeClientReferenceResponse)))

        val result: Future[Result] = controller.changeClientReference(utr, agentOwnReference)(fakeRequest)

        status(result) shouldBe OK

        contentAsJson(result) shouldBe Json.toJson(changeClientReferenceResponse)

        verify(mockService, times(1)).changeClientReference(any(), any(), any(), any())(any[HeaderCarrier])
        verifyNoMoreInteractions(mockService)

      }

      "return 403: Forbidden when the service returns Left(HasNoClientErrors) " in new Setup {
        val errorResponse: HasNoClientErrors = HasNoClientErrors("No clients found")

        when(mockService.changeClientReference(any(), any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.successful(Left(errorResponse)))

        val result: Future[Result] = controller.changeClientReference(utr, agentOwnReference)(fakeRequest)

        status(result) shouldBe FORBIDDEN

        (contentAsJson(result) \ "error").as[String] shouldBe "Requested Client is not accessible: No clients found"

        verify(mockService, times(1)).changeClientReference(any(), any(), any(), any())(any[HeaderCarrier])
        verifyNoMoreInteractions(mockService)
      }

      "return 409: Conflict when the service returns Left(ClientSizeGreaterThanOne) " in new Setup {
        val errorResponse: ClientSizeGreaterThanOne = ClientSizeGreaterThanOne("Multiple clients found")

        when(mockService.changeClientReference(any(), any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.successful(Left(errorResponse)))

        val result: Future[Result] = controller.changeClientReference(utr, agentOwnReference)(fakeRequest)

        status(result) shouldBe CONFLICT

        (contentAsJson(result) \ "error")
          .as[String] shouldBe "Requested response has multiple clients: Multiple clients found"

        verify(mockService, times(1)).changeClientReference(any(), any(), any(), any())(any[HeaderCarrier])
        verifyNoMoreInteractions(mockService)
      }

      "returns status code BAD_GATEWAY when Upstream error is returned" in new Setup {
        val err: UpstreamErrorResponse =
          UpstreamErrorResponse("Upstream services not available", BAD_GATEWAY, BAD_GATEWAY)

        when(mockService.changeClientReference(any(), any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.failed(err))

        val result: Future[Result] = controller.changeClientReference(utr, agentOwnReference)(fakeRequest)

        status(result) shouldBe BAD_GATEWAY

        (contentAsJson(result) \ "error").as[String] shouldBe "Upstream services not available"
      }

      "return 500: INTERNAL_SERVER_ERROR when ChangeClientReferenceService returns SystemException" in new Setup {

        when(mockService.changeClientReference(any(), any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.failed(SystemException("Illegal state of messageId")))

        val result: Future[Result] = controller.changeClientReference(utr, agentOwnReference)(fakeRequest)

        status(result) shouldBe INTERNAL_SERVER_ERROR

        (contentAsJson(result) \ "error").as[String] shouldBe "Error while changing client Reference"

        verify(mockService, times(1)).changeClientReference(any(), any(), any(), any())(any[HeaderCarrier])
        verifyNoMoreInteractions(mockService)

      }

      "return 500 INTERNAL_SERVER_ERROR when ChangeClientReferenceService returns IllegalStateArgumentException" in new Setup {

        when(mockService.changeClientReference(any(), any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.failed(IllegalArgumentException("Unparseable UTR")))

        val result: Future[Result] = controller.changeClientReference(utr, agentOwnReference)(fakeRequest)

        status(result) shouldBe INTERNAL_SERVER_ERROR

        (contentAsJson(result) \ "error").as[String] shouldBe "Error while changing client Reference"

        verify(mockService, times(1)).changeClientReference(any(), any(), any(), any())(any[HeaderCarrier])
        verifyNoMoreInteractions(mockService)

      }

      "return 500 INTERNAL_SERVER_ERROR when ChangeClientReferenceService returns an Exception" in new Setup {
        when(mockService.changeClientReference(any(), any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.failed(new RuntimeException("Boom")))

        val result: Future[Result] = controller.changeClientReference(utr, agentOwnReference)(fakeRequest)

        status(result) shouldBe INTERNAL_SERVER_ERROR

        (contentAsJson(result) \ "error").as[String] shouldBe "Error while changing client Reference"

        verify(mockService, times(1)).changeClientReference(any(), any(), any(), any())(any[HeaderCarrier])
        verifyNoMoreInteractions(mockService)
      }
    }

    "when irAgentReference is not found in the request" should {
      "return BadRequest when IRAgentReference or CredentialId is not found in the request" in new Setup {
        override val controller: ChangeClientReferenceController =
          new ChangeClientReferenceController(cc, fakeIdentifierActionWithoutAgentReference, mockService)

        val result: Future[Result] = controller.changeClientReference(utr, agentOwnReference)(fakeRequest)

        status(result) shouldBe BAD_REQUEST

        verifyNoInteractions(mockService)
      }
    }

  }
}
