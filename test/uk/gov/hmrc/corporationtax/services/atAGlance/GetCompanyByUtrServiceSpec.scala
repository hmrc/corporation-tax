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

package uk.gov.hmrc.corporationtax.services.atAGlance

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito
import org.mockito.Mockito.{times, verify, when}
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar
import org.scalatestplus.mockito.MockitoSugar.mock
import play.api.mvc.ControllerComponents
import play.api.test.Helpers.stubControllerComponents
import uk.gov.hmrc.corporationtax.connectors.atAGlance.GetCompanyByUtrRdsProxyConnector
import uk.gov.hmrc.corporationtax.models.atAGlance.{Company, CompanyByUtr}
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class GetCompanyByUtrServiceSpec extends AnyWordSpec with Matchers with ScalaFutures with MockitoSugar {

  private trait BaseSetup {
    implicit val hc: HeaderCarrier = HeaderCarrier()

    private val cc: ControllerComponents = stubControllerComponents()
    implicit val ec: ExecutionContext    = cc.executionContext

    val mockRds: GetCompanyByUtrRdsProxyConnector = mock[GetCompanyByUtrRdsProxyConnector]
    val service                                   = new GetCompanyByUtrService(mockRds)

    val taxReferenceNumber: Long = 4567891230L

    val multipleMixedCompanies: CompanyByUtr = CompanyByUtr(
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
  }

  "GetCompanyByUtrService.getCompanyByUtr" should {

    "delegate to connector and successfully return multiple companies" in new BaseSetup {

      when(mockRds.getCompanyByUtr(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(multipleMixedCompanies))

      val result: CompanyByUtr = service.getCompanyByUtr(taxReferenceNumber).futureValue

      result shouldBe multipleMixedCompanies

      verify(mockRds).getCompanyByUtr(any())(any[HeaderCarrier])

      verify(mockRds, times(1)).getCompanyByUtr(any())(any[HeaderCarrier])

    }

    "propagate any errors or exceptions from connector" in new BaseSetup {

      when(mockRds.getCompanyByUtr(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      val ex: RuntimeException = intercept[RuntimeException] {
        service.getCompanyByUtr(taxReferenceNumber).futureValue
      }

      ex.getMessage should include("boom")

      verify(mockRds, times(1)).getCompanyByUtr(any())(any[HeaderCarrier])

    }
  }
}
