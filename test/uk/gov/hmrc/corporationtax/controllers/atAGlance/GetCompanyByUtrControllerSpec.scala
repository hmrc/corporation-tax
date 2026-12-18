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

package uk.gov.hmrc.corporationtax.controllers.atAGlance

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, verifyNoInteractions, when}
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar.mock
import play.api.http.Status
import play.api.libs.json.Json
import play.api.mvc.{AnyContentAsEmpty, ControllerComponents, Result}
import play.api.test.Helpers.*
import play.api.test.{FakeRequest, Helpers}
import uk.gov.hmrc.corporationtax.controllers.base.SpecBase
import uk.gov.hmrc.corporationtax.models.atAGlance.{Company, CompanyByUtr}
import uk.gov.hmrc.corporationtax.services.atAGlance.GetCompanyByUtrService
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}

import scala.concurrent.{ExecutionContext, Future}

class GetCompanyByUtrControllerSpec extends SpecBase {

  private trait Fixture {
    val mockService: GetCompanyByUtrService = mock[GetCompanyByUtrService]
    private val cc: ControllerComponents    = stubControllerComponents()

    implicit val ec: ExecutionContext                    = cc.executionContext
    val fakeRequest: FakeRequest[AnyContentAsEmpty.type] = FakeRequest("GET", "/company-by-tax-reference")
    val multipleMixedCompanies: CompanyByUtr             = CompanyByUtr(
      List(
        Company(
          utr = "1234567890",
          crn = None,
          companyName = None,
          irAgentId = None,
          agentOwnRef = None
        ),
        Company(
          utr = "1234567890",
          crn = Some("12345678"),
          companyName = Some("Acme Trading Ltd"),
          irAgentId = Some("123456"),
          agentOwnRef = Some("ACME-001")
        ),
        Company(
          utr = "1234567890",
          crn = None,
          companyName = Some("Trading Ltd"),
          irAgentId = None,
          agentOwnRef = None
        ),
        Company(
          utr = "1234567890",
          crn = None,
          companyName = None,
          irAgentId = None,
          agentOwnRef = Some("TRADING123")
        )
      )
    )

    val emptyCompany: CompanyByUtr = CompanyByUtr(
      companyByUtr = List.empty
    )

    val controller               = new GetCompanyByUtrController(cc, fakeIdentifierAction, mockService)
    val taxReferenceNumber: Long = 4567891230L

  }

  "GET /getComapnyByUtr " should {

    "return 200: OK with multiple company List " in new Fixture {
      when(mockService.getCompanyByUtr(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(multipleMixedCompanies))

      val result: Future[Result] = controller.getCompanyByUtr(taxReferenceNumber)(fakeRequest)
      status(result) shouldBe Status.OK

      contentAsJson(result) shouldBe Json.toJson(multipleMixedCompanies)

      verify(mockService).getCompanyByUtr(any())(any[HeaderCarrier])
    }
    "return 200: OK for empty List response " in new Fixture {

      when(mockService.getCompanyByUtr(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(emptyCompany))

      val result: Future[Result] = controller.getCompanyByUtr(taxReferenceNumber)(fakeRequest)
      status(result) shouldBe Status.OK

      contentAsJson(result) shouldBe Json.toJson(emptyCompany)

      verify(mockService).getCompanyByUtr(any())(any[HeaderCarrier])
    }

    "returns status code BAD_GATEWAY when Upstream error is returned" in new Fixture {
      val err: UpstreamErrorResponse = UpstreamErrorResponse("Rds-cache service unavailable", BAD_GATEWAY, BAD_GATEWAY)

      when(mockService.getCompanyByUtr(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(err))

      val result: Future[Result] = controller.getCompanyByUtr(taxReferenceNumber)(fakeRequest)

      status(result) shouldBe BAD_GATEWAY

      (contentAsJson(result) \ "message").as[String] shouldBe "Rds-cache service unavailable"
    }

    "return 500: INTERNAL_SERVER_ERROR" in new Fixture {
      when(mockService.getCompanyByUtr(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("unexpected")))

      val result: Future[Result] = controller.getCompanyByUtr(taxReferenceNumber)(fakeRequest)

      status(result)                               shouldBe Status.INTERNAL_SERVER_ERROR
      (contentAsJson(result) \ "error").as[String] shouldBe "Failed to retrieve companies by UTR"

      verify(mockService).getCompanyByUtr(any())(any[HeaderCarrier])
    }

    "return 400: BAD_REQUEST when IRAgentReference has not been provided" in new Fixture {
      override val controller: GetCompanyByUtrController =
        new GetCompanyByUtrController(cc, fakeIdentifierActionWithoutAgentReference, mockService)

      when(mockService.getCompanyByUtr(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(emptyCompany))

      val result: Future[Result] = controller.getCompanyByUtr(taxReferenceNumber)(fakeRequest)
      status(result) shouldBe Status.BAD_REQUEST

      contentAsJson(result) shouldBe Json.obj(
        "message" -> "Request could not be processed: the IR agent reference and/or credential ID is missing from the authenticated session"
      )

      verifyNoInteractions(mockService)
    }

  }

}
