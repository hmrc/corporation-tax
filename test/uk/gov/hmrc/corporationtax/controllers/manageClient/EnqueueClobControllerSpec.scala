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

import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{verify, when}
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar.mock
import play.api.http.Status
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.Result
import play.api.test.Helpers.*
import play.api.test.{FakeRequest, Helpers}
import uk.gov.hmrc.corporationtax.controllers.base.SpecBase
import uk.gov.hmrc.corporationtax.helpers.manageClient.EnqueueHelper
import uk.gov.hmrc.corporationtax.services.manageClient.EnqueueClobService
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class EnqueueClobControllerSpec extends SpecBase with EnqueueHelper {

  private trait Setup {
    val mockService: EnqueueClobService = mock[EnqueueClobService]

    val cc                            = Helpers.stubControllerComponents()
    implicit val ec: ExecutionContext = cc.executionContext

    def jsonRequest(body: JsValue): FakeRequest[JsValue] =
      FakeRequest(POST, "/enqueue-clob")
        .withHeaders(CONTENT_TYPE -> JSON, ACCEPT -> JSON)
        .withBody(body)

    val controller =
      new EnqueueClobController(mockService, fakeIdentifierAction, Helpers.stubControllerComponents())
  }

  "POST /enqueue-clob" should {

    "return 200 and a successful response of enqueue clob " in new Setup {
      when(mockService.enqueueClob(any())(any[HeaderCarrier])).thenReturn(Future.successful(enqueue))

      val request: FakeRequest[JsValue] = jsonRequest(Json.toJson(enqueueClobRequest))

      val result: Future[Result] = controller.enqueueClob()(request)

      status(result)        shouldBe Status.OK
      contentAsJson(result) shouldBe Json.toJson(enqueue)

      verify(mockService).enqueueClob(eqTo(enqueueClobRequest))(any[HeaderCarrier])
    }

    "return 500 INTERNAL_SERVER_ERROR" in new Setup {
      when(mockService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("error")))

      val request: FakeRequest[JsValue] = jsonRequest(Json.toJson(enqueueClobRequest))

      val result: Future[Result] = controller.enqueueClob()(request)

      status(result)                               shouldBe Status.INTERNAL_SERVER_ERROR
      (contentAsJson(result) \ "error").as[String] shouldBe "Failed to retrieve enqueue CLOB"

      verify(mockService).enqueueClob(eqTo(enqueueClobRequest))(any[HeaderCarrier])
    }
  }
}
