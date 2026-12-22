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

package uk.gov.hmrc.corporationtax.connectors.atAGlance

import com.github.tomakehurst.wiremock.client.WireMock.*
import org.scalatest.BeforeAndAfterEach
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.http.Status.{BAD_REQUEST, INTERNAL_SERVER_ERROR, NOT_FOUND, OK}
import uk.gov.hmrc.corporationtax.config.AppConfig
import uk.gov.hmrc.corporationtax.itutils.ApplicationWithWiremock
import uk.gov.hmrc.corporationtax.testdata.atAGlance.CompanyByUtrHelper
import uk.gov.hmrc.http.HeaderCarrier

class GetCompanyByUtrRdsProxyConnectorISpec
  extends AnyWordSpec
    with Matchers
    with ScalaFutures
    with IntegrationPatience
    with ApplicationWithWiremock
    with BeforeAndAfterEach
    with CompanyByUtrHelper {

  implicit val hc: HeaderCarrier = HeaderCarrier()

  implicit private val appConfig: AppConfig = app.injector.instanceOf[AppConfig]
  private val connector: GetCompanyByUtrRdsProxyConnector =
    app.injector.instanceOf[GetCompanyByUtrRdsProxyConnector]

  "getCompanyByUtr" should {

    def url(taxRef: Long) =
      s"${appConfig.rdsDatacacheProxyEndpoint}/company-by-tax-reference/$taxRef"

    "return CompanyByUtr with empty list from BE with status code OK" in {
      stubFor(
        get(urlPathEqualTo(url(1234567890L)))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(
                s"""
                   |{
                   |  "companyByUtr": []
                   |}
                   |""".stripMargin
              )
          )
      )

      val result = connector.getCompanyByUtr(1234567890L).futureValue
      result mustEqual emptyCompany
    }
    "return company by UTR with multiple companies and from BE with status code OK" in {
      stubFor(
        get(urlPathEqualTo(url(4567891230L)))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(
                s"""
                   |{
                   |  "companyByUtr": [
                   |    {
                   |      "utr": "1234567890"
                   |    },
                   |    {
                   |      "utr": "1234567890",
                   |      "crn": "12345678",
                   |      "companyName": "Acme Trading Ltd",
                   |      "irAgentId": "123456",
                   |      "agentOwnRef": "ACME-001"
                   |    },
                   |    {
                   |      "utr": "1234567890",
                   |      "companyName": "Trading Ltd"
                   |    },
                   |    {
                   |      "utr": "1234567890",
                   |      "agentOwnRef": "TRADING123"
                   |    }
                   |  ]
                   |}
                   |""".stripMargin
              )
          )
      )

      val result = connector.getCompanyByUtr(4567891230L).futureValue
      result mustEqual multipleMixedCompanies
    }

    "return company by UTR with single full company and from BE with status code OK" in {
      stubFor(
        get(urlPathEqualTo(url(7830308806L)))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(
                s"""
                   |{
                   |  "companyByUtr": [
                   |    {
                   |      "utr": "7830308806",
                   |      "crn": "12345678",
                   |      "companyName": "Acme Trading Ltd",
                   |      "irAgentId": "123456",
                   |      "agentOwnRef": "ACME-001"
                   |    }
                   |  ]
                   |}
                   |""".stripMargin
              )
          )
      )

      val result = connector.getCompanyByUtr(7830308806L).futureValue
      result mustEqual singleFullCompany
    }

    "return company by UTR with single minimal company and from BE with status code OK" in {
      stubFor(
        get(urlPathEqualTo(url(6423400194L)))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withBody(
                s"""
                   |{
                   |  "companyByUtr": [
                   |    {
                   |      "utr": "6423400194"
                   |    }
                   |  ]
                   |}
                   |""".stripMargin
              )
          )
      )

      val result = connector.getCompanyByUtr(6423400194L).futureValue
      result mustEqual singleMinimalCompany
    }


    "return INTERNAL_ERROR when service failed" in {
      stubFor(
        get(urlPathEqualTo(url(9876543210L)))
          .willReturn(
            aResponse()
              .withStatus(INTERNAL_SERVER_ERROR)
              .withBody("boom")
          )
      )

      val ex = intercept[Exception] {
        connector.getCompanyByUtr(9876543210L).futureValue
      }
      ex.getMessage.toLowerCase must include("boom")
    }
    "return 400 when BE returns BAD_REQUEST " in {
      stubFor(
        get(urlPathEqualTo(url(9876543210L)))
          .willReturn(
            aResponse()
              .withStatus(BAD_REQUEST)
              .withBody("Invalid Request")
          )
      )

      val ex = intercept[Exception] {
        connector.getCompanyByUtr(9876543210L).futureValue
      }
      ex.getMessage must include("Invalid Request")
    }

    "return 404 when BE returns NOT_FOUND " in {
      stubFor(
        get(urlPathEqualTo(url(9876543210L)))
          .willReturn(
            aResponse()
              .withStatus(NOT_FOUND)
              .withBody("Not found")
          )
      )

      val ex = intercept[Exception] {
        connector.getCompanyByUtr(9876543210L).futureValue
      }
      ex.getMessage must include("Not found")
    }
  }

}