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
import org.mockito.Mockito.{verify, when}
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar.mock
import play.api.http.Status
import play.api.libs.json.Json
import play.api.mvc.{AnyContentAsEmpty, ControllerComponents, Result}
import play.api.test.Helpers.*
import play.api.test.{FakeRequest, Helpers}
import uk.gov.hmrc.corporationtax.controllers.base.SpecBase
import uk.gov.hmrc.corporationtax.models.manageClient.{EnqueueMessageHeaderRequest, EnqueueMessageHeaderResponse}
import uk.gov.hmrc.corporationtax.services.manageClient.EnqueueMessageHeaderService
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class EnqueueMessageHeaderControllerSpec extends SpecBase {

  private trait Fixture {
    val mockService: EnqueueMessageHeaderService = mock[EnqueueMessageHeaderService]
    private val cc: ControllerComponents         = stubControllerComponents()

    implicit val ec: ExecutionContext                    = cc.executionContext
    val fakeRequest: FakeRequest[AnyContentAsEmpty.type] = FakeRequest("POST", "/enqueue-message-header")
    val controller                                       = new EnqueueMessageHeaderController(mockService, fakeIdentifierAction, cc)

    val request = EnqueueMessageHeaderRequest(
      sender = "Portal",
      queue = "AGTAUTH",
      replyQueue = "",
      correlationId = "",
      filter = "RemoveClient"
    )

    val response = EnqueueMessageHeaderResponse(messageID = 12345L)

  }

  "POST /enqueue-message-header" should {

    "return 200: OK with EnqueueMessageHeaderResponse" in new Fixture {
      when(mockService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(response))

      val result: Future[Result] = controller.enqueueMessageHeader()(fakeRequest)
      status(result) shouldBe Status.OK

      contentAsJson(result) shouldBe Json.toJson(response)

      verify(mockService).enqueueMessageHeader(any())(any[HeaderCarrier])
    }

    "return 500: INTERNAL_SERVER_ERROR" in new Fixture {
      when(mockService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("unexpected")))

      val result: Future[Result] = controller.enqueueMessageHeader()(fakeRequest)

      status(result)                               shouldBe Status.INTERNAL_SERVER_ERROR
      (contentAsJson(result) \ "error").as[String] shouldBe "Failed to post enqueue message header"

      verify(mockService).enqueueMessageHeader(any())(any[HeaderCarrier])
    }
  }

}
