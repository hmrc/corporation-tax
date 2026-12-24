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

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, verifyNoInteractions, when}
import org.scalatestplus.mockito.MockitoSugar.mock
import play.api.http.Status
import play.api.libs.json.Json
import play.api.mvc.{AnyContentAsEmpty, ControllerComponents, Result}
import play.api.test.Helpers.*
import play.api.test.FakeRequest
import uk.gov.hmrc.corporationtax.controllers.base.SpecBase
import uk.gov.hmrc.corporationtax.models.{
  RemoveClientEmptyError, RemoveClientErrors, RemoveClientInvalidMessageStateError, RemoveClientSizeGreaterThanOneError,
  RemoveClientUnauthorisedErrors
}
import uk.gov.hmrc.corporationtax.models.manageClient.{RemoveClientResponse, RemoveClientTrackingStatus}
import uk.gov.hmrc.corporationtax.services.manageClient.{RemoveClientByUtrService, RemoveClientTrackingService}
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}

import scala.concurrent.{ExecutionContext, Future}

class RemoveClientByUtrControllerSpec extends SpecBase {

  private trait Fixture {
    val mockService: RemoveClientByUtrService = mock[RemoveClientByUtrService]

    val mockRemoveClientTrackingService: RemoveClientTrackingService =
      mock[RemoveClientTrackingService]

    val cc: ControllerComponents = stubControllerComponents()

    implicit val ec: ExecutionContext                    = cc.executionContext
    val fakeRequest: FakeRequest[AnyContentAsEmpty.type] =
      FakeRequest("POST", "/remove-client-by-utr")

    val removeClientStatusExceptionMessage: String =
      "Failed to remove client. messageId was less than 0."

    val noResponse: Either[RemoveClientInvalidMessageStateError, RemoveClientResponse] =
      Left(RemoveClientInvalidMessageStateError("Bad Request"))

    val removeEitherClientStatusSuccess: Either[RemoveClientErrors, RemoveClientResponse] =
      Right(RemoveClientResponse(true))

    val removeEitherClientStatusFailedTooMany: Either[RemoveClientSizeGreaterThanOneError, RemoveClientResponse] =
      Left(RemoveClientSizeGreaterThanOneError("Multiple clients found"))

    val removeEitherClientStatusEmptyClient: Either[RemoveClientEmptyError, RemoveClientResponse] =
      Left(RemoveClientEmptyError("No clients found"))

    val removeEitherClientStatusHasNoClient: Either[RemoveClientUnauthorisedErrors, RemoveClientResponse] =
      Left(RemoveClientUnauthorisedErrors("No clients found"))

    val controller = new RemoveClientByUtrController(
      cc,
      fakeIdentifierAction,
      mockService,
      mockRemoveClientTrackingService
    )

    val utr = "HX7373"
  }

  "POST /remove-client-by-utr " should {

    "return 200: OK with client removed and tracked" in new Fixture {
      when(mockService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(removeEitherClientStatusSuccess))

      when(mockRemoveClientTrackingService.removeClientTracking(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(RemoveClientTrackingStatus(true)))

      val result: Future[Result] = controller.removeClientByUtr(utr)(fakeRequest)

      status(result) shouldBe Status.OK

      contentAsJson(result) shouldBe Json.toJson(RemoveClientResponse(true))

      verify(mockService).removeClientByUtr(any(), any(), any())(any[HeaderCarrier])

      verify(mockRemoveClientTrackingService)
        .removeClientTracking(any(), any(), any())(any[HeaderCarrier])
    }

    "return 409: Failed to remove client, multiple clients found" in new Fixture {
      when(mockService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(removeEitherClientStatusFailedTooMany))

      val result: Future[Result] = controller.removeClientByUtr(utr)(fakeRequest)

      status(result) shouldBe CONFLICT

      (contentAsJson(result) \ "error")
        .as[String] shouldBe "Requested response has multiple clients: Multiple clients found"

      verify(mockService).removeClientByUtr(any(), any(), any())(any[HeaderCarrier])

      verifyNoInteractions(mockRemoveClientTrackingService)
    }

    "return 409: Failed to remove client, empty client" in new Fixture {
      when(mockService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(removeEitherClientStatusEmptyClient))

      val result: Future[Result] = controller.removeClientByUtr(utr)(fakeRequest)

      status(result) shouldBe CONFLICT

      (contentAsJson(result) \ "error")
        .as[String] shouldBe "Requested response has no clients: No clients found"

      verify(mockService).removeClientByUtr(any(), any(), any())(any[HeaderCarrier])

      verifyNoInteractions(mockRemoveClientTrackingService)
    }

    "return 403: Failed to remove client, has no clients" in new Fixture {
      when(mockService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(removeEitherClientStatusHasNoClient))

      val result: Future[Result] = controller.removeClientByUtr(utr)(fakeRequest)

      status(result) shouldBe FORBIDDEN

      (contentAsJson(result) \ "error")
        .as[String] shouldBe "Requested Client is not accessible: No clients found"

      verify(mockService).removeClientByUtr(any(), any(), any())(any[HeaderCarrier])

      verifyNoInteractions(mockRemoveClientTrackingService)
    }

    "returns status code BAD_GATEWAY when Upstream error is returned" in new Fixture {
      val err: UpstreamErrorResponse =
        UpstreamErrorResponse("Rds-cache service unavailable", BAD_GATEWAY, BAD_GATEWAY)

      when(mockService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(err))

      val result: Future[Result] = controller.removeClientByUtr(utr)(fakeRequest)

      status(result) shouldBe BAD_GATEWAY

      (contentAsJson(result) \ "message")
        .as[String] shouldBe "Rds-cache service unavailable"

      verifyNoInteractions(mockRemoveClientTrackingService)
    }

    "return 500: INTERNAL_SERVER_ERROR" in new Fixture {
      when(mockService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("unexpected")))

      val result: Future[Result] = controller.removeClientByUtr(utr)(fakeRequest)

      status(result) shouldBe Status.INTERNAL_SERVER_ERROR

      (contentAsJson(result) \ "error")
        .as[String] shouldBe "Failed to remove client"

      verify(mockService).removeClientByUtr(any(), any(), any())(any[HeaderCarrier])

      verifyNoInteractions(mockRemoveClientTrackingService)
    }

    "return 500: INTERNAL_SERVER_ERROR when client removal tracking fails" in new Fixture {
      when(mockService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(removeEitherClientStatusSuccess))

      when(mockRemoveClientTrackingService.removeClientTracking(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("Tracking failed")))

      val result: Future[Result] = controller.removeClientByUtr(utr)(fakeRequest)

      status(result) shouldBe Status.INTERNAL_SERVER_ERROR

      (contentAsJson(result) \ "error")
        .as[String] shouldBe "Failed to remove client"

      verify(mockService).removeClientByUtr(any(), any(), any())(any[HeaderCarrier])

      verify(mockRemoveClientTrackingService)
        .removeClientTracking(any(), any(), any())(any[HeaderCarrier])
    }

    "return 200: OK without tracking when changeStatus is false" in new Fixture {
      when(mockService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(Right(RemoveClientResponse(false))))

      val result: Future[Result] = controller.removeClientByUtr(utr)(fakeRequest)

      status(result) shouldBe Status.OK

      contentAsJson(result) shouldBe Json.toJson(RemoveClientResponse(false))

      verifyNoInteractions(mockRemoveClientTrackingService)
    }

    "return 400: BAD_REQUEST when IRAgentReference has not been provided" in new Fixture {
      override val controller: RemoveClientByUtrController =
        new RemoveClientByUtrController(
          cc,
          fakeIdentifierActionWithoutAgentReference,
          mockService,
          mockRemoveClientTrackingService
        )

      when(mockService.removeClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(noResponse))

      val result: Future[Result] = controller.removeClientByUtr(utr)(fakeRequest)

      status(result) shouldBe Status.BAD_REQUEST

      contentAsJson(result) shouldBe Json.obj(
        "message" -> "Request could not be processed: the IR agent reference, credential ID and/or agent code is missing from the authenticated request"
      )

      verifyNoInteractions(mockService, mockRemoveClientTrackingService)
    }
  }
}
